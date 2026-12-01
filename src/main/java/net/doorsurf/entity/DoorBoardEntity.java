package net.doorsurf.entity;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ItemStackParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Prancha de surf feita de uma porta.
 * <ul>
 *   <li>Porta de madeira: surfa na água (mais rápida que o barco).</li>
 *   <li>Porta de ferro: surfa na lava, muito devagar, e derrete depois de um tempo.</li>
 *   <li>Qualquer porta: no gelo se comporta como o barco (desliza e é rapidíssima).</li>
 *   <li>Bater em algo / aterrissar fora da água ou do gelo quebra a prancha e dropa a porta.</li>
 * </ul>
 * A física e as manobras rodam no cliente de quem pilota (como o barco vanilla). Ângulos de manobra,
 * quedas e quebras são enviados ao servidor por pacotes; o calor da lava é calculado no servidor.
 */
public class DoorBoardEntity extends Entity {
    private static final TrackedData<ItemStack> DOOR_STACK =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
    private static final TrackedData<Float> TRICK_SPIN =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> TRICK_FLIP =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> TRICK_KICK =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Boolean> TRICK_GRAB =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
    private static final TrackedData<Integer> HEAT =
            DataTracker.registerData(DoorBoardEntity.class, TrackedDataHandlerRegistry.INTEGER);

    // --- Água (blocos/tick). Barco ~0.4 de velocidade máxima na água. ---
    private static final double WATER_ACCEL = 0.05;     // aceleração para frente
    private static final double WATER_DRAG = 0.93;      // velocidade máx. ≈ ACCEL / (1 - DRAG) ≈ 0.71 (~14 m/s)
    private static final double REVERSE_FACTOR = 0.25;  // ré é bem mais fraca
    private static final double SIDE_GRIP = 0.80;       // quanto do deslize lateral sobra a cada tick
    private static final double FLOAT_SINK = 0.12;      // quanto a prancha afunda abaixo da superfície
    private static final double BOOST_MULT = 1.55;      // correr: velocidade máx. ≈ 1.1 (~22 m/s)
    private static final double SUPER_TURBO_MULT = 2.0; // barra de manobras cheia

    // --- Lava (porta de ferro): MUITO lenta e com tempo limitado ---
    private static final double LAVA_ACCEL = 0.012;     // velocidade máx. ≈ 0.12 (~2,4 m/s)
    private static final double LAVA_DRAG = 0.90;
    private static final double LAVA_BOOST_MULT = 1.25;
    private static final double LAVA_FLOAT_SINK = 0.05; // fica mais alta para o jogador não encostar na lava
    public static final int LAVA_MAX_HEAT = 500;        // ticks na lava até derreter (25 s)

    // --- Gelo: igual ao barco (atrito = escorregadio do bloco: gelo 0.98, gelo azul 0.989) ---
    private static final double ICE_ACCEL = 0.04;       // aceleração do barco
    private static final float ICE_MIN_SLIPPERINESS = 0.9f;

    // --- Terra ---
    private static final double LAND_ACCEL = 0.004;
    private static final double LAND_DRAG = 0.5;

    // --- Geral ---
    private static final float TURN_ACCEL = 1.1f;       // graus/tick² ao segurar A/D
    private static final float TURN_DAMP = 0.78f;
    private static final float STANCE_ANGLE = 90.0f;    // corpo de lado (base "regular": pé esquerdo à frente)
    private static final double CRASH_SPEED = 0.3;      // bater fora da água acima disso quebra a prancha
    private static final double CRASH_FALL_SPEED = 0.6; // cair no chão mais rápido que isso quebra

    // --- Manobras ---
    private static final int MAX_CHARGE = 15;           // ticks segurando Espaço para o ollie máximo
    private static final float SPIN_RATE = 15.0f;       // graus/tick com A/D no ar (360 em ~1,2 s)
    private static final float FLIP_RATE = 14.0f;       // graus/tick com W/S no ar
    private static final int KICKFLIP_TICKS = 10;       // 360° de kickflip em meio segundo
    private static final float LAND_TOLERANCE = 55.0f;  // graus de folga para aterrissar limpo
    private static final int COMBO_WINDOW = 80;         // ticks para emendar a próxima manobra no combo
    private static final int SUPER_TURBO_TICKS = 140;
    private static final float METER_PER_POINT = 1.0f / 3000.0f;

    private enum Surface { FLUID, ICE, GROUND, AIR }

    private float yawVelocity;
    private float lean, prevLean;
    private Surface lastSurface = Surface.AIR;

    // Controles definidos pelo cliente do piloto
    private boolean boosting;
    private boolean jumpHeld, prevJumpHeld;
    private int kickQueue;

    // Estado das manobras (no cliente do piloto; nos outros, espelhado do DataTracker)
    private int chargeTicks;
    private boolean airborne;
    private int airTicks;
    private int offSurfaceTicks;
    private float spin, flip, kick;
    private float prevSpin, prevFlip, prevKick;
    private int kickRemaining;
    private boolean grabbing;
    private int grabTicks;

    // Pontuação
    private int comboCount, comboTimer, comboScore;
    private float meter;
    private int superTurbo;
    @Nullable private Text pendingMessage;
    private boolean pendingWipeout;
    private boolean pendingCrash;
    private boolean crashed;

    private int lerpTicks;
    private double lerpX, lerpY, lerpZ;
    private double lerpYaw, lerpPitch;

    public DoorBoardEntity(EntityType<? extends DoorBoardEntity> type, World world) {
        super(type, world);
        this.intersectionChecked = true;
    }

    // ---------------------------------------------------------------- dados

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(DOOR_STACK, new ItemStack(Items.OAK_DOOR));
        builder.add(TRICK_SPIN, 0f);
        builder.add(TRICK_FLIP, 0f);
        builder.add(TRICK_KICK, 0f);
        builder.add(TRICK_GRAB, false);
        builder.add(HEAT, 0);
    }

    public ItemStack getDoorStack() {
        return this.dataTracker.get(DOOR_STACK);
    }

    public void setDoorStack(ItemStack stack) {
        this.dataTracker.set(DOOR_STACK, stack.copyWithCount(1));
    }

    /** Porta de ferro = prancha de lava. */
    public boolean isIron() {
        return this.getDoorStack().isOf(Items.IRON_DOOR);
    }

    private TagKey<Fluid> ridingFluid() {
        return this.isIron() ? FluidTags.LAVA : FluidTags.WATER;
    }

    public int getHeat() {
        return this.dataTracker.get(HEAT);
    }

    @Override
    public boolean isFireImmune() {
        return this.isIron() || super.isFireImmune();
    }

    /** Chamado no servidor ao receber o estado de manobra do piloto. */
    public void setSyncedTrickState(float spin, float flip, float kick, boolean grab) {
        this.dataTracker.set(TRICK_SPIN, spin);
        this.dataTracker.set(TRICK_FLIP, flip);
        this.dataTracker.set(TRICK_KICK, kick);
        this.dataTracker.set(TRICK_GRAB, grab);
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        if (nbt.contains("Door")) {
            ItemStack.fromNbt(this.getRegistryManager(), nbt.get("Door")).ifPresent(this::setDoorStack);
        }
        this.dataTracker.set(HEAT, nbt.getInt("Heat"));
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.put("Door", this.getDoorStack().encode(this.getRegistryManager()));
        nbt.putInt("Heat", this.getHeat());
    }

    // ------------------------------------------------- controles (cliente do piloto)

    public boolean isBoosting() {
        return this.boosting;
    }

    public void setBoosting(boolean boosting) {
        this.boosting = boosting;
    }

    public void setJumpHeld(boolean held) {
        this.jumpHeld = held;
    }

    public void queueKickflip() {
        if (this.airborne && this.kickQueue < 3) {
            this.kickQueue++;
        }
    }

    // --------------------------------------------------- leitura para render/HUD

    public float getLean(float tickDelta) {
        return MathHelper.lerp(tickDelta, this.prevLean, this.lean);
    }

    public float getSpin(float tickDelta) {
        return MathHelper.lerp(tickDelta, this.prevSpin, this.spin);
    }

    public float getFlip(float tickDelta) {
        return MathHelper.lerp(tickDelta, this.prevFlip, this.flip);
    }

    public float getKick(float tickDelta) {
        return MathHelper.lerp(tickDelta, this.prevKick, this.kick);
    }

    public boolean isGrabbing() {
        return this.grabbing;
    }

    public boolean isAirborne() {
        return this.airborne;
    }

    public float getCharge() {
        return this.chargeTicks / (float) MAX_CHARGE;
    }

    public float getMeter() {
        return this.meter;
    }

    public int getSuperTurboTicks() {
        return this.superTurbo;
    }

    public int getComboCount() {
        return this.comboTimer > 0 ? this.comboCount : 0;
    }

    /** Mensagem pendente para a barra de ação (lida e limpa pelo cliente). */
    @Nullable
    public Text pollMessage() {
        Text m = this.pendingMessage;
        this.pendingMessage = null;
        return m;
    }

    /** true uma vez quando o piloto caiu (o cliente avisa o servidor). */
    public boolean pollWipeout() {
        boolean w = this.pendingWipeout;
        this.pendingWipeout = false;
        return w;
    }

    /** true uma vez quando a prancha bateu e quebrou (o cliente avisa o servidor). */
    public boolean pollCrash() {
        boolean c = this.pendingCrash;
        this.pendingCrash = false;
        return c;
    }

    // ------------------------------------------------------------- interação

    @Override
    public ActionResult interact(PlayerEntity player, Hand hand) {
        if (player.shouldCancelInteraction()) {
            return ActionResult.PASS;
        }
        if (!this.getWorld().isClient) {
            return player.startRiding(this) ? ActionResult.CONSUME : ActionResult.PASS;
        }
        return ActionResult.SUCCESS;
    }

    @Override
    public boolean damage(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        if (this.getWorld().isClient || this.isRemoved()) {
            return true;
        }
        if (source.getAttacker() instanceof PlayerEntity player) {
            if (!player.getAbilities().creativeMode) {
                this.dropStack(this.getDoorStack().copy());
            }
            this.discard();
        }
        return true;
    }

    @Override
    public boolean canHit() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengerList().isEmpty();
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof PlayerEntity player ? player : null;
    }

    @Override
    public ItemStack getPickBlockStack() {
        return this.getDoorStack().copy();
    }

    // -------------------------------------------------------------- passageiro

    @Override
    protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
        // O jogador fica EM PÉ na prancha: compensa o deslocamento de "sentado" do jogador (0.6).
        double lift = passenger instanceof PlayerEntity ? 0.6 : 0.0;
        // -0.12: compensa os pés que sobem com as pernas abertas da pose agachada
        return new Vec3d(0.0, dimensions.height() + lift - 0.12, 0.0);
    }

    @Override
    protected void updatePassengerPosition(Entity passenger, Entity.PositionUpdater positionUpdater) {
        super.updatePassengerPosition(passenger, positionUpdater);
        passenger.setYaw(passenger.getYaw() + this.yawVelocity);
        passenger.setHeadYaw(passenger.getHeadYaw() + this.yawVelocity);
        if (passenger instanceof LivingEntity living) {
            living.setBodyYaw(this.getYaw() + STANCE_ANGLE);
        }
    }

    @Override
    public void onPassengerLookAround(Entity passenger) {
        if (passenger instanceof LivingEntity living) {
            living.setBodyYaw(this.getYaw() + STANCE_ANGLE);
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        this.resetTrick();
        this.chargeTicks = 0;
        this.comboCount = 0;
        this.comboTimer = 0;
        this.comboScore = 0;
        this.superTurbo = 0;
        this.boosting = false;
        this.jumpHeld = false;
    }

    // -------------------------------------------------------------------- tick

    @Override
    public void tick() {
        super.tick();
        this.tickLerp();

        if (this.isLogicalSideForUpdatingMovement()) {
            this.updateMotion();
            Vec3d before = this.getVelocity();
            boolean wasAirborne = this.airborne;
            this.move(MovementType.SELF, before);
            this.checkCrash(before, wasAirborne);
        } else {
            this.setVelocity(Vec3d.ZERO);
            this.mirrorSyncedTrickState();
        }

        if (!this.getWorld().isClient && !this.isRemoved()) {
            this.tickHeat();
        }

        // inclinação: quanto a prancha girou neste tick, suavizado
        this.prevLean = this.lean;
        float turn = MathHelper.wrapDegrees(this.getYaw() - this.prevYaw);
        this.lean += (turn - this.lean) * 0.3f;

        if (this.getWorld().isClient) {
            this.spawnClientParticles();
        }
    }

    private void mirrorSyncedTrickState() {
        this.prevSpin = this.spin;
        this.prevFlip = this.flip;
        this.prevKick = this.kick;
        this.spin = this.dataTracker.get(TRICK_SPIN);
        this.flip = this.dataTracker.get(TRICK_FLIP);
        this.kick = this.dataTracker.get(TRICK_KICK);
        this.grabbing = this.dataTracker.get(TRICK_GRAB);
        // voltou a zero = aterrissou: não interpola "desgirando"
        if (this.spin == 0f) this.prevSpin = 0f;
        if (this.flip == 0f) this.prevFlip = 0f;
        if (this.kick == 0f) this.prevKick = 0f;
    }

    private void spawnClientParticles() {
        World world = this.getWorld();
        boolean iron = this.isIron();

        // Calor: fumaça e faíscas cada vez mais frequentes
        int heat = this.getHeat();
        if (iron && heat > 0 && this.random.nextFloat() < heat / (float) LAVA_MAX_HEAT + 0.05f) {
            world.addParticle(heat > LAVA_MAX_HEAT * 3 / 4 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    this.getX() + (this.random.nextDouble() - 0.5) * 1.2, this.getY() + 0.3,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 1.2, 0, 0.05, 0);
            if (heat > LAVA_MAX_HEAT / 2 && this.random.nextInt(4) == 0) {
                world.addParticle(ParticleTypes.LAVA, this.getX(), this.getY() + 0.2, this.getZ(), 0, 0, 0);
            }
        }

        // Rastro
        if (!this.hasPassengers() || this.airborne || !this.isOnFluid()) {
            return;
        }
        double speed = this.getVelocity().horizontalLength();
        double minSpeed = iron ? 0.05 : 0.25;
        int attempts = this.superTurbo > 0 ? 6 : this.boosting ? 3 : 1;
        for (int i = 0; i < attempts; i++) {
            if (speed > minSpeed && this.random.nextFloat() < Math.max(speed, iron ? 0.3 : 0)) {
                Vec3d back = Vec3d.fromPolar(0, this.getYaw()).multiply(-0.8);
                var particle = iron ? ParticleTypes.SMOKE
                        : this.superTurbo > 0 && i % 2 == 0 ? ParticleTypes.BUBBLE_POP : ParticleTypes.SPLASH;
                world.addParticle(particle,
                        this.getX() + back.x + (this.random.nextDouble() - 0.5) * 0.6,
                        this.getY() + 0.1,
                        this.getZ() + back.z + (this.random.nextDouble() - 0.5) * 0.6,
                        0, 0.1, 0);
            }
        }
    }

    private void updateMotion() {
        boolean iron = this.isIron();
        double surface = this.getFluidSurface(this.ridingFluid());
        boolean onFluid = !Double.isNaN(surface) && surface >= this.getY() - 0.2;
        boolean grounded = this.isOnGround();
        float slip = grounded && !onFluid ? this.getGroundSlipperiness() : 0.6f;
        boolean onIce = grounded && !onFluid && slip >= ICE_MIN_SLIPPERINESS;
        boolean rideable = onFluid || onIce;
        this.lastSurface = onFluid ? Surface.FLUID : onIce ? Surface.ICE : grounded ? Surface.GROUND : Surface.AIR;

        float forwardInput = 0f;
        float sideInput = 0f;
        LivingEntity rider = this.getControllingPassenger();
        if (rider != null) {
            forwardInput = rider.forwardSpeed;
            sideInput = rider.sidewaysSpeed;
        }

        this.prevSpin = this.spin;
        this.prevFlip = this.flip;
        this.prevKick = this.kick;

        Vec3d forward = Vec3d.fromPolar(0, this.getYaw());

        // ---------------------------------------------------------- manobras
        if (onFluid || grounded) {
            this.offSurfaceTicks = 0;
        } else {
            this.offSurfaceTicks++;
        }

        if (this.airborne) {
            this.airTicks++;
            this.spin += sideInput * SPIN_RATE;
            this.flip += forwardInput * FLIP_RATE;
            if (this.kickRemaining == 0 && this.kickQueue > 0) {
                this.kickQueue--;
                this.kickRemaining = KICKFLIP_TICKS;
            }
            if (this.kickRemaining > 0) {
                this.kick += 360.0f / KICKFLIP_TICKS;
                this.kickRemaining--;
            }
            this.grabbing = this.boosting;
            if (this.grabbing) {
                this.grabTicks++;
            }
            if (this.airTicks > 3 && (onFluid || grounded)) {
                this.land(forward, this.lastSurface);
                if (this.crashed) {
                    return;
                }
            }
        } else if (rider != null && this.offSurfaceTicks > 6
                && this.getVelocity().horizontalLength() > 0.3) {
            this.startAir(); // caiu de uma borda / cachoeira em velocidade: vale manobra
        }

        // ollie: segurar Espaço carrega, soltar pula (na água, na lava ou no gelo)
        if (!this.airborne && rideable && rider != null) {
            if (this.jumpHeld) {
                this.chargeTicks = Math.min(this.chargeTicks + 1, MAX_CHARGE);
            } else if (this.prevJumpHeld && this.chargeTicks > 0) {
                this.ollie(iron && onFluid);
                onFluid = false;
                onIce = false;
            } else {
                this.chargeTicks = 0;
            }
        } else if (!this.airborne) {
            this.chargeTicks = 0;
        }
        this.prevJumpHeld = this.jumpHeld;

        // combo expira se ficar muito tempo sem manobra
        if (!this.airborne && this.comboTimer > 0 && --this.comboTimer == 0) {
            if (this.comboCount >= 2) {
                this.pendingMessage = Text.translatable("message.doorsurf.combo_end", this.comboCount, this.comboScore)
                        .formatted(Formatting.AQUA);
            }
            this.comboCount = 0;
            this.comboScore = 0;
        }
        if (this.superTurbo > 0) {
            this.superTurbo--;
        }

        // ------------------------------------------------------------- física
        // Giro (A/D) — no ar, A/D gira a manobra em vez de virar a prancha
        if (!this.airborne) {
            float turnFactor = onFluid ? (iron ? 0.5f : 1f) : onIce ? 1f : 0.3f;
            this.yawVelocity -= sideInput * TURN_ACCEL * turnFactor;
        }
        this.yawVelocity *= TURN_DAMP;
        this.setYaw(this.getYaw() + this.yawVelocity);
        forward = Vec3d.fromPolar(0, this.getYaw());

        Vec3d vel = this.getVelocity();
        Vec3d horiz = new Vec3d(vel.x, 0, vel.z);
        double along = horiz.dotProduct(forward);
        Vec3d lateral = horiz.subtract(forward.multiply(along));
        double vy = vel.y;

        if (this.airborne || (!onFluid && !grounded)) {
            along *= 0.99;
            lateral = lateral.multiply(0.99);
            vy = (vy - 0.04) * 0.98;
        } else if (onFluid && iron) {
            double mult = this.boosting ? LAVA_BOOST_MULT : 1.0;
            double accel = forwardInput > 0 ? LAVA_ACCEL * mult : LAVA_ACCEL * REVERSE_FACTOR;
            along = (along + forwardInput * accel) * LAVA_DRAG;
            lateral = lateral.multiply(SIDE_GRIP);
            double target = surface - LAVA_FLOAT_SINK;
            vy = vy * 0.5 + (target - this.getY()) * 0.25;
        } else if (onFluid) {
            double mult = this.superTurbo > 0 ? SUPER_TURBO_MULT : this.boosting ? BOOST_MULT : 1.0;
            double accel = forwardInput > 0 ? WATER_ACCEL * mult : WATER_ACCEL * REVERSE_FACTOR;
            along = (along + forwardInput * accel) * WATER_DRAG;
            lateral = lateral.multiply(SIDE_GRIP);
            double target = surface - FLOAT_SINK;
            vy = vy * 0.5 + (target - this.getY()) * 0.25;
        } else if (onIce) {
            // Igual ao barco: acelera para onde aponta, mas a velocidade escorrega (quase sem atrito)
            double mult = this.superTurbo > 0 ? SUPER_TURBO_MULT : 1.0;
            double accel = forwardInput > 0 ? ICE_ACCEL * mult : ICE_ACCEL * 0.5;
            along = (along + forwardInput * accel) * slip;
            lateral = lateral.multiply(slip);
            vy = (vy - 0.04) * 0.98;
        } else {
            along = (along + forwardInput * LAND_ACCEL) * LAND_DRAG;
            lateral = lateral.multiply(LAND_DRAG);
            vy = (vy - 0.04) * 0.98;
        }

        Vec3d newHoriz = forward.multiply(along).add(lateral);
        this.setVelocity(newHoriz.x, vy, newHoriz.z);
    }

    /** Bateu de frente em algo, ou caiu forte no chão, fora da água/lava/gelo → quebra. */
    private void checkCrash(Vec3d before, boolean wasAirborne) {
        if (this.crashed || this.isRemoved()) {
            return;
        }
        boolean offRideable = this.lastSurface == Surface.GROUND || this.lastSurface == Surface.AIR;
        if (this.horizontalCollision && offRideable && before.horizontalLength() > CRASH_SPEED) {
            this.crash();
            return;
        }
        // queda forte no chão comum sem estar em manobra (manobras são resolvidas em land())
        if (!wasAirborne && this.isOnGround() && before.y < -CRASH_FALL_SPEED
                && this.getGroundSlipperiness() < ICE_MIN_SLIPPERINESS) {
            this.crash();
        }
    }

    private void crash() {
        if (this.crashed) {
            return;
        }
        this.crashed = true;
        this.setVelocity(Vec3d.ZERO);
        this.resetTrick();
        if (this.getWorld().isClient) {
            this.pendingCrash = true;
            this.pendingMessage = Text.translatable("message.doorsurf.board_broke").formatted(Formatting.RED, Formatting.BOLD);
        } else {
            this.breakBoard(true);
        }
    }

    /** Servidor: quebra a prancha com partículas e som da porta; dropa o item se pedido. */
    public void breakBoard(boolean drop) {
        if (!(this.getWorld() instanceof ServerWorld world) || this.isRemoved()) {
            return;
        }
        ItemStack stack = this.getDoorStack();
        world.spawnParticles(new ItemStackParticleEffect(ParticleTypes.ITEM, stack),
                this.getX(), this.getY() + 0.3, this.getZ(), 30, 0.5, 0.2, 0.5, 0.12);
        SoundEvent sound = stack.getItem() instanceof BlockItem blockItem
                ? blockItem.getBlock().getDefaultState().getSoundGroup().getBreakSound()
                : SoundEvents.ENTITY_ITEM_BREAK;
        world.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundCategory.NEUTRAL, 1.2f, 0.8f);
        world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_ITEM_BREAK,
                SoundCategory.NEUTRAL, 0.8f, 0.9f);
        boolean creative = this.getControllingPassenger() instanceof PlayerEntity p && p.getAbilities().creativeMode;
        if (drop && !creative) {
            this.dropStack(stack.copy());
        }
        this.discard();
    }

    /** Servidor: calor da prancha de ferro na lava; madeira na lava queima na hora. */
    private void tickHeat() {
        ServerWorld world = (ServerWorld) this.getWorld();
        if (!this.isIron()) {
            if (this.isInLava()) {
                world.spawnParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 20, 0.5, 0.2, 0.5, 0.02);
                world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ENTITY_GENERIC_BURN,
                        SoundCategory.NEUTRAL, 1.0f, 1.0f);
                this.discard(); // porta de madeira queima, não dropa
            }
            return;
        }

        int heat = this.getHeat();
        boolean onLava = this.isOnFluid() || this.isInLava();
        heat = onLava ? heat + 1 : Math.max(0, heat - 2);
        this.dataTracker.set(HEAT, heat);

        if (onLava && heat % 20 == 0) {
            world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BLOCK_LAVA_POP,
                    SoundCategory.NEUTRAL, 0.4f + heat / (float) LAVA_MAX_HEAT, 0.8f);
        }
        if (heat == LAVA_MAX_HEAT * 3 / 4 && this.getControllingPassenger() instanceof PlayerEntity player) {
            player.sendMessage(Text.translatable("message.doorsurf.overheat").formatted(Formatting.GOLD, Formatting.BOLD), true);
        }
        if (heat >= LAVA_MAX_HEAT) {
            world.spawnParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.3, this.getZ(), 20, 0.5, 0.2, 0.5, 0.1);
            world.spawnParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 25, 0.5, 0.3, 0.5, 0.05);
            world.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BLOCK_LAVA_EXTINGUISH,
                    SoundCategory.NEUTRAL, 1.2f, 0.7f);
            if (this.getControllingPassenger() instanceof PlayerEntity player) {
                player.sendMessage(Text.translatable("message.doorsurf.melted").formatted(Formatting.RED, Formatting.BOLD), true);
            }
            this.discard(); // derreteu: não dropa
        }
    }

    private void ollie(boolean lava) {
        double speed = Math.min(this.getVelocity().horizontalLength(), 1.2);
        double vy = (0.36 + 0.22 * this.getCharge() + speed * 0.2) * (lava ? 0.7 : 1.0);
        Vec3d v = this.getVelocity();
        this.setVelocity(v.x, vy, v.z);
        this.startAir();
        this.chargeTicks = 0;
        this.playLocal(lava ? SoundEvents.BLOCK_LAVA_POP : SoundEvents.ENTITY_PLAYER_SPLASH, 0.4f, 1.4f);
    }

    private void startAir() {
        this.resetTrick();
        this.airborne = true;
        this.airTicks = 0;
    }

    private void resetTrick() {
        this.airborne = false;
        this.spin = this.flip = this.kick = 0f;
        this.prevSpin = this.prevFlip = this.prevKick = 0f;
        this.kickRemaining = 0;
        this.kickQueue = 0;
        this.grabbing = false;
        this.grabTicks = 0;
    }

    private void land(Vec3d forward, Surface surface) {
        // Aterrissou no chão comum (fora da água/lava/gelo): a porta quebra
        if (surface == Surface.GROUND) {
            this.crash();
            return;
        }

        float spinOff = Math.abs(MathHelper.wrapDegrees(this.spin));
        float flipOff = Math.abs(MathHelper.wrapDegrees(this.flip));
        float kickOff = Math.abs(MathHelper.wrapDegrees(this.kick));
        boolean clean = spinOff < LAND_TOLERANCE && flipOff < LAND_TOLERANCE && kickOff < LAND_TOLERANCE;

        if (!clean) {
            this.wipeout();
            this.resetTrick();
            return;
        }

        int spins = Math.round(Math.abs(this.spin) / 360f);
        int flips = Math.round(Math.abs(this.flip) / 360f);
        int kicks = Math.round(Math.abs(this.kick) / 360f);

        List<String> parts = new ArrayList<>();
        int points = 0;
        if (kicks > 0) {
            parts.add(multi(kicks, "Kickflip"));
            points += 250 * kicks;
        }
        if (spins > 0) {
            parts.add(String.valueOf(spins * 360));
            points += 300 * spins;
        }
        if (flips > 0) {
            parts.add(multi(flips, this.flip > 0 ? "Frontflip" : "Backflip"));
            points += 500 * flips;
        }
        if (this.grabTicks >= 4) {
            parts.add("Grab");
            points += 8 * this.grabTicks;
        }

        if (!parts.isEmpty()) {
            points = (points + this.airTicks * 3) * parts.size();
            this.comboCount = this.comboTimer > 0 ? this.comboCount + 1 : 1;
            this.comboTimer = COMBO_WINDOW;
            int gained = points * this.comboCount;
            this.comboScore += gained;

            MutableText msg = Text.literal(String.join(" + ", parts)).formatted(Formatting.GOLD, Formatting.BOLD);
            if (this.comboCount > 1) {
                msg.append(Text.literal("  x" + this.comboCount).formatted(Formatting.AQUA, Formatting.BOLD));
            }
            msg.append(Text.literal("  +" + gained).formatted(Formatting.GREEN));

            this.meter += gained * METER_PER_POINT;
            if (this.meter >= 1f) {
                this.meter = 0f;
                this.superTurbo = SUPER_TURBO_TICKS;
                msg.append(Text.literal("  ").append(
                        Text.translatable("message.doorsurf.super_turbo").formatted(Formatting.LIGHT_PURPLE, Formatting.BOLD)));
                this.playLocal(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.6f, 1.6f);
            } else {
                this.playLocal(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 0.9f + 0.1f * Math.min(this.comboCount, 6));
            }
            this.pendingMessage = msg;

            // aterrissagem limpa = impulso
            this.setVelocity(this.getVelocity().add(forward.multiply(0.12 + 0.06 * parts.size())));
        }
        this.playLocal(surface == Surface.ICE ? SoundEvents.BLOCK_GLASS_STEP
                : this.isIron() ? SoundEvents.BLOCK_LAVA_POP : SoundEvents.ENTITY_GENERIC_SPLASH, 0.35f, 1.3f);
        this.resetTrick();
    }

    private static String multi(int n, String name) {
        return n == 1 ? name : n == 2 ? "Double " + name : n == 3 ? "Triple " + name : n + "x " + name;
    }

    private void wipeout() {
        this.pendingWipeout = true;
        this.pendingMessage = Text.translatable("message.doorsurf.wipeout").formatted(Formatting.RED, Formatting.BOLD);
        this.comboCount = 0;
        this.comboTimer = 0;
        this.comboScore = 0;
        this.setVelocity(this.getVelocity().multiply(0.2));
        this.playLocal(SoundEvents.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.0f);
        World world = this.getWorld();
        for (int i = 0; i < 30; i++) {
            world.addParticle(this.isIron() ? ParticleTypes.LAVA : ParticleTypes.SPLASH,
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.0,
                    this.getY() + 0.3,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.0,
                    0, 0.3, 0);
        }
    }

    /** Som só para o piloto (no cliente dele; no servidor seria ignorado). */
    private void playLocal(SoundEvent sound, float volume, float pitch) {
        if (this.getControllingPassenger() instanceof PlayerEntity player) {
            this.getWorld().playSound(player, this.getX(), this.getY(), this.getZ(), sound,
                    SoundCategory.PLAYERS, volume, pitch);
        }
    }

    private boolean isOnFluid() {
        double surface = this.getFluidSurface(this.ridingFluid());
        return !Double.isNaN(surface) && surface >= this.getY() - 0.2;
    }

    /** Média do "escorregadio" dos blocos sob a prancha (gelo 0.98, gelo azul 0.989, comum 0.6). */
    private float getGroundSlipperiness() {
        Box box = this.getBoundingBox();
        double y = box.minY - 0.05;
        double[][] points = {
                {(box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2},
                {box.minX + 0.1, box.minZ + 0.1}, {box.maxX - 0.1, box.minZ + 0.1},
                {box.minX + 0.1, box.maxZ - 0.1}, {box.maxX - 0.1, box.maxZ - 0.1}};
        float total = 0f;
        int count = 0;
        for (double[] p : points) {
            BlockState state = this.getWorld().getBlockState(BlockPos.ofFloored(p[0], y, p[1]));
            if (!state.isAir()) {
                total += state.getBlock().getSlipperiness();
                count++;
            }
        }
        return count == 0 ? 0.6f : total / count;
    }

    /** Altura (Y) da superfície do fluido sob a prancha, ou NaN se não houver. */
    private double getFluidSurface(TagKey<Fluid> tag) {
        Box box = this.getBoundingBox();
        int minX = MathHelper.floor(box.minX);
        int maxX = MathHelper.ceil(box.maxX);
        int minY = MathHelper.floor(box.minY) - 1;
        int maxY = MathHelper.ceil(box.maxY) + 1;
        int minZ = MathHelper.floor(box.minZ);
        int maxZ = MathHelper.ceil(box.maxZ);
        double best = Double.NaN;
        BlockPos.Mutable pos = new BlockPos.Mutable();
        World world = this.getWorld();
        for (int x = minX; x < maxX; x++) {
            for (int z = minZ; z < maxZ; z++) {
                for (int y = minY; y < maxY; y++) {
                    pos.set(x, y, z);
                    FluidState fluid = world.getFluidState(pos);
                    if (fluid.isIn(tag)) {
                        double h = y + fluid.getHeight(world, pos);
                        if (Double.isNaN(best) || h > best) {
                            best = h;
                        }
                    }
                }
            }
        }
        return best;
    }

    @Override
    protected double getGravity() {
        return 0.0; // gravidade aplicada manualmente em updateMotion
    }

    // --------------------------------------------- interpolação (outros jogadores)

    @Override
    public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYaw = yaw;
        this.lerpPitch = pitch;
        this.lerpTicks = 10;
    }

    private void tickLerp() {
        if (this.isLogicalSideForUpdatingMovement()) {
            this.lerpTicks = 0;
            this.updateTrackedPosition(this.getX(), this.getY(), this.getZ());
        }
        if (this.lerpTicks > 0) {
            this.lerpPosAndRotation(this.lerpTicks, this.lerpX, this.lerpY, this.lerpZ, this.lerpYaw, this.lerpPitch);
            this.lerpTicks--;
        }
    }
}
