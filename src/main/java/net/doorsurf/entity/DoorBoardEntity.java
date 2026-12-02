package net.doorsurf.entity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
//? if <1.21.6 {
import net.minecraft.nbt.CompoundTag;
//?} else {
/*import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
*///?}
//? if >=1.21.5 && <26.3 {
/*import net.minecraft.world.entity.InterpolationHandler;
*///?} else if >=26.3 {
/*import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
*///?}
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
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
    private static final EntityDataAccessor<ItemStack> DOOR_STACK =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> TRICK_SPIN =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TRICK_FLIP =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> TRICK_KICK =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> TRICK_GRAB =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> HEAT =
            SynchedEntityData.defineId(DoorBoardEntity.class, EntityDataSerializers.INT);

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

    // Estado das manobras (no cliente do piloto; nos outros, espelhado do SynchedEntityData)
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
    @Nullable private Component pendingMessage;
    private boolean pendingWipeout;
    private boolean pendingCrash;
    private boolean crashed;

    // Interpolação de posição para os outros jogadores
    //? if <1.21.5 {
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private double lerpYRot, lerpXRot;
    //?} else if <26.3
    /*private final InterpolationHandler interpolation = new InterpolationHandler(this, 3);*/

    public DoorBoardEntity(EntityType<? extends DoorBoardEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    // ---------------------------------------------------------------- dados

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DOOR_STACK, new ItemStack(Items.OAK_DOOR));
        builder.define(TRICK_SPIN, 0f);
        builder.define(TRICK_FLIP, 0f);
        builder.define(TRICK_KICK, 0f);
        builder.define(TRICK_GRAB, false);
        builder.define(HEAT, 0);
    }

    public ItemStack getDoorStack() {
        return this.entityData.get(DOOR_STACK);
    }

    public void setDoorStack(ItemStack stack) {
        this.entityData.set(DOOR_STACK, stack.copyWithCount(1));
    }

    /** Porta de ferro = prancha de lava. */
    public boolean isIron() {
        return this.getDoorStack().is(Items.IRON_DOOR);
    }

    private TagKey<Fluid> ridingFluid() {
        return this.isIron() ? FluidTags.LAVA : FluidTags.WATER;
    }

    public int getHeat() {
        return this.entityData.get(HEAT);
    }

    @Override
    public boolean fireImmune() {
        return this.isIron() || super.fireImmune();
    }

    /** Chamado no servidor ao receber o estado de manobra do piloto. */
    public void setSyncedTrickState(float spin, float flip, float kick, boolean grab) {
        this.entityData.set(TRICK_SPIN, spin);
        this.entityData.set(TRICK_FLIP, flip);
        this.entityData.set(TRICK_KICK, kick);
        this.entityData.set(TRICK_GRAB, grab);
    }

    //? if <1.21.6 {
    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Door")) {
            ItemStack.parse(this.registryAccess(), tag.get("Door")).ifPresent(this::setDoorStack);
        }
        //? if <1.21.5 {
        this.entityData.set(HEAT, tag.getInt("Heat"));
        //?} else
        /*this.entityData.set(HEAT, tag.getIntOr("Heat", 0));*/
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Door", this.getDoorStack().save(this.registryAccess()));
        tag.putInt("Heat", this.getHeat());
    }
    //?} else {
    /*@Override
    protected void readAdditionalSaveData(ValueInput input) {
        input.read("Door", ItemStack.CODEC).ifPresent(this::setDoorStack);
        this.entityData.set(HEAT, input.getIntOr("Heat", 0));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("Door", ItemStack.CODEC, this.getDoorStack());
        output.putInt("Heat", this.getHeat());
    }
    *///?}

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

    public float getLean(float partialTick) {
        return Mth.lerp(partialTick, this.prevLean, this.lean);
    }

    public float getSpin(float partialTick) {
        return Mth.lerp(partialTick, this.prevSpin, this.spin);
    }

    public float getFlip(float partialTick) {
        return Mth.lerp(partialTick, this.prevFlip, this.flip);
    }

    public float getKick(float partialTick) {
        return Mth.lerp(partialTick, this.prevKick, this.kick);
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
    public Component pollMessage() {
        Component m = this.pendingMessage;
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
    //? if <26.1 {
    public InteractionResult interact(Player player, InteractionHand hand) {
    //?} else
    /*public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {*/
        if (player.isSecondaryUseActive()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide()) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    //? if <1.21.2 {
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level() instanceof ServerLevel level) {
            this.hurtOnServer(level, source);
        }
        return true;
    }
    //?} else {
    /*@Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        this.hurtOnServer(level, source);
        return true;
    }
    *///?}

    /** Um jogador bateu na prancha: dropa a porta (menos no Criativo). */
    private void hurtOnServer(ServerLevel level, DamageSource source) {
        if (this.isRemoved()) {
            return;
        }
        if (source.getEntity() instanceof Player player) {
            if (!player.getAbilities().instabuild) {
                this.dropDoor(level);
            }
            this.discard();
        }
    }

    private void dropDoor(ServerLevel level) {
        //? if <1.21.2 {
        this.spawnAtLocation(this.getDoorStack().copy());
        //?} else
        /*this.spawnAtLocation(level, this.getDoorStack().copy());*/
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    @Override
    @Nullable
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    public ItemStack getPickResult() {
        return this.getDoorStack().copy();
    }

    // -------------------------------------------------------------- passageiro

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        // O jogador fica EM PÉ na prancha: compensa o deslocamento de "sentado" do jogador (0.6).
        double lift = passenger instanceof Player ? 0.6 : 0.0;
        // -0.12: compensa os pés que sobem com as pernas abertas da pose agachada
        return new Vec3(0.0, dimensions.height() + lift - 0.12, 0.0);
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        passenger.setYRot(passenger.getYRot() + this.yawVelocity);
        passenger.setYHeadRot(passenger.getYHeadRot() + this.yawVelocity);
        if (passenger instanceof LivingEntity living) {
            living.setYBodyRot(this.getYRot() + STANCE_ANGLE);
        }
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        if (passenger instanceof LivingEntity living) {
            living.setYBodyRot(this.getYRot() + STANCE_ANGLE);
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

    /** Quem calcula a física: o cliente do piloto, ou o servidor quando ninguém pilota. */
    private boolean isPhysicsAuthority() {
        //? if <1.21.5 {
        return this.isControlledByLocalInstance();
        //?} else
        /*return this.isLocalInstanceAuthoritative();*/
    }

    @Override
    public void tick() {
        super.tick();
        this.tickLerp();

        if (this.isPhysicsAuthority()) {
            this.updateMotion();
            Vec3 before = this.getDeltaMovement();
            boolean wasAirborne = this.airborne;
            this.move(MoverType.SELF, before);
            this.checkCrash(before, wasAirborne);
        } else {
            this.setDeltaMovement(Vec3.ZERO);
            this.mirrorSyncedTrickState();
        }

        if (!this.level().isClientSide() && !this.isRemoved()) {
            this.tickHeat();
        }

        // inclinação: quanto a prancha girou neste tick, suavizado
        this.prevLean = this.lean;
        float turn = Mth.wrapDegrees(this.getYRot() - this.yRotO);
        this.lean += (turn - this.lean) * 0.3f;

        if (this.level().isClientSide()) {
            this.spawnClientParticles();
        }
    }

    private void mirrorSyncedTrickState() {
        this.prevSpin = this.spin;
        this.prevFlip = this.flip;
        this.prevKick = this.kick;
        this.spin = this.entityData.get(TRICK_SPIN);
        this.flip = this.entityData.get(TRICK_FLIP);
        this.kick = this.entityData.get(TRICK_KICK);
        this.grabbing = this.entityData.get(TRICK_GRAB);
        // voltou a zero = aterrissou: não interpola "desgirando"
        if (this.spin == 0f) this.prevSpin = 0f;
        if (this.flip == 0f) this.prevFlip = 0f;
        if (this.kick == 0f) this.prevKick = 0f;
    }

    private void spawnClientParticles() {
        Level level = this.level();
        boolean iron = this.isIron();

        // Calor: fumaça e faíscas cada vez mais frequentes
        int heat = this.getHeat();
        if (iron && heat > 0 && this.random.nextFloat() < heat / (float) LAVA_MAX_HEAT + 0.05f) {
            level.addParticle(heat > LAVA_MAX_HEAT * 3 / 4 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE,
                    this.getX() + (this.random.nextDouble() - 0.5) * 1.2, this.getY() + 0.3,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 1.2, 0, 0.05, 0);
            if (heat > LAVA_MAX_HEAT / 2 && this.random.nextInt(4) == 0) {
                level.addParticle(ParticleTypes.LAVA, this.getX(), this.getY() + 0.2, this.getZ(), 0, 0, 0);
            }
        }

        // Rastro
        if (!this.isVehicle() || this.airborne || !this.isOnFluid()) {
            return;
        }
        double speed = this.getDeltaMovement().horizontalDistance();
        double minSpeed = iron ? 0.05 : 0.25;
        int attempts = this.superTurbo > 0 ? 6 : this.boosting ? 3 : 1;
        for (int i = 0; i < attempts; i++) {
            if (speed > minSpeed && this.random.nextFloat() < Math.max(speed, iron ? 0.3 : 0)) {
                Vec3 back = Vec3.directionFromRotation(0, this.getYRot()).scale(-0.8);
                ParticleOptions particle = iron ? ParticleTypes.SMOKE
                        : this.superTurbo > 0 && i % 2 == 0 ? ParticleTypes.BUBBLE_POP : ParticleTypes.SPLASH;
                level.addParticle(particle,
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
        boolean grounded = this.onGround();
        float slip = grounded && !onFluid ? this.getGroundSlipperiness() : 0.6f;
        boolean onIce = grounded && !onFluid && slip >= ICE_MIN_SLIPPERINESS;
        boolean rideable = onFluid || onIce;
        this.lastSurface = onFluid ? Surface.FLUID : onIce ? Surface.ICE : grounded ? Surface.GROUND : Surface.AIR;

        float forwardInput = 0f;
        float sideInput = 0f;
        LivingEntity rider = this.getControllingPassenger();
        if (rider != null) {
            forwardInput = rider.zza;
            sideInput = rider.xxa;
        }

        this.prevSpin = this.spin;
        this.prevFlip = this.flip;
        this.prevKick = this.kick;

        Vec3 forward = Vec3.directionFromRotation(0, this.getYRot());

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
                && this.getDeltaMovement().horizontalDistance() > 0.3) {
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
                this.pendingMessage = Component.translatable("message.doorsurf.combo_end", this.comboCount, this.comboScore)
                        .withStyle(ChatFormatting.AQUA);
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
        this.setYRot(this.getYRot() + this.yawVelocity);
        forward = Vec3.directionFromRotation(0, this.getYRot());

        Vec3 vel = this.getDeltaMovement();
        Vec3 horiz = new Vec3(vel.x, 0, vel.z);
        double along = horiz.dot(forward);
        Vec3 lateral = horiz.subtract(forward.scale(along));
        double vy = vel.y;

        if (this.airborne || (!onFluid && !grounded)) {
            along *= 0.99;
            lateral = lateral.scale(0.99);
            vy = (vy - 0.04) * 0.98;
        } else if (onFluid && iron) {
            double mult = this.boosting ? LAVA_BOOST_MULT : 1.0;
            double accel = forwardInput > 0 ? LAVA_ACCEL * mult : LAVA_ACCEL * REVERSE_FACTOR;
            along = (along + forwardInput * accel) * LAVA_DRAG;
            lateral = lateral.scale(SIDE_GRIP);
            double target = surface - LAVA_FLOAT_SINK;
            vy = vy * 0.5 + (target - this.getY()) * 0.25;
        } else if (onFluid) {
            double mult = this.superTurbo > 0 ? SUPER_TURBO_MULT : this.boosting ? BOOST_MULT : 1.0;
            double accel = forwardInput > 0 ? WATER_ACCEL * mult : WATER_ACCEL * REVERSE_FACTOR;
            along = (along + forwardInput * accel) * WATER_DRAG;
            lateral = lateral.scale(SIDE_GRIP);
            double target = surface - FLOAT_SINK;
            vy = vy * 0.5 + (target - this.getY()) * 0.25;
        } else if (onIce) {
            // Igual ao barco: acelera para onde aponta, mas a velocidade escorrega (quase sem atrito)
            double mult = this.superTurbo > 0 ? SUPER_TURBO_MULT : 1.0;
            double accel = forwardInput > 0 ? ICE_ACCEL * mult : ICE_ACCEL * 0.5;
            along = (along + forwardInput * accel) * slip;
            lateral = lateral.scale(slip);
            vy = (vy - 0.04) * 0.98;
        } else {
            along = (along + forwardInput * LAND_ACCEL) * LAND_DRAG;
            lateral = lateral.scale(LAND_DRAG);
            vy = (vy - 0.04) * 0.98;
        }

        Vec3 newHoriz = forward.scale(along).add(lateral);
        this.setDeltaMovement(newHoriz.x, vy, newHoriz.z);
    }

    /** Bateu de frente em algo, ou caiu forte no chão, fora da água/lava/gelo → quebra. */
    private void checkCrash(Vec3 before, boolean wasAirborne) {
        if (this.crashed || this.isRemoved()) {
            return;
        }
        boolean offRideable = this.lastSurface == Surface.GROUND || this.lastSurface == Surface.AIR;
        if (this.horizontalCollision && offRideable && before.horizontalDistance() > CRASH_SPEED) {
            this.crash();
            return;
        }
        // queda forte no chão comum sem estar em manobra (manobras são resolvidas em land())
        if (!wasAirborne && this.onGround() && before.y < -CRASH_FALL_SPEED
                && this.getGroundSlipperiness() < ICE_MIN_SLIPPERINESS) {
            this.crash();
        }
    }

    private void crash() {
        if (this.crashed) {
            return;
        }
        this.crashed = true;
        this.setDeltaMovement(Vec3.ZERO);
        this.resetTrick();
        if (this.level().isClientSide()) {
            this.pendingCrash = true;
            this.pendingMessage = Component.translatable("message.doorsurf.board_broke").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        } else {
            this.breakBoard(true);
        }
    }

    /** Servidor: quebra a prancha com partículas e som da porta; dropa o item se pedido. */
    public void breakBoard(boolean drop) {
        if (!(this.level() instanceof ServerLevel level) || this.isRemoved()) {
            return;
        }
        ItemStack stack = this.getDoorStack();
        //? if <26.1 {
        ItemParticleOption pieces = new ItemParticleOption(ParticleTypes.ITEM, stack);
        //?} else
        /*ItemParticleOption pieces = new ItemParticleOption(ParticleTypes.ITEM, stack.getItem());*/
        level.sendParticles(pieces,
                this.getX(), this.getY() + 0.3, this.getZ(), 30, 0.5, 0.2, 0.5, 0.12);
        SoundEvent sound = stack.getItem() instanceof BlockItem blockItem
                ? blockItem.getBlock().defaultBlockState().getSoundType().getBreakSound()
                : SoundEvents.WOOD_BREAK;
        level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.NEUTRAL, 1.2f, 0.8f);
        boolean creative = this.getControllingPassenger() instanceof Player p && p.getAbilities().instabuild;
        if (drop && !creative) {
            this.dropDoor(level);
        }
        this.discard();
    }

    /** Servidor: calor da prancha de ferro na lava; madeira na lava queima na hora. */
    private void tickHeat() {
        ServerLevel level = (ServerLevel) this.level();
        if (!this.isIron()) {
            if (this.isInLava()) {
                level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 0.3, this.getZ(), 20, 0.5, 0.2, 0.5, 0.02);
                level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.GENERIC_BURN,
                        SoundSource.NEUTRAL, 1.0f, 1.0f);
                this.discard(); // porta de madeira queima, não dropa
            }
            return;
        }

        int heat = this.getHeat();
        boolean onLava = this.isOnFluid() || this.isInLava();
        heat = onLava ? heat + 1 : Math.max(0, heat - 2);
        this.entityData.set(HEAT, heat);

        if (onLava && heat % 20 == 0) {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LAVA_POP,
                    SoundSource.NEUTRAL, 0.4f + heat / (float) LAVA_MAX_HEAT, 0.8f);
        }
        if (heat == LAVA_MAX_HEAT * 3 / 4 && this.getControllingPassenger() instanceof Player player) {
            showActionBar(player, Component.translatable("message.doorsurf.overheat").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        }
        if (heat >= LAVA_MAX_HEAT) {
            level.sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 0.3, this.getZ(), 20, 0.5, 0.2, 0.5, 0.1);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.5, this.getZ(), 25, 0.5, 0.3, 0.5, 0.05);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.LAVA_EXTINGUISH,
                    SoundSource.NEUTRAL, 1.2f, 0.7f);
            if (this.getControllingPassenger() instanceof Player player) {
                showActionBar(player, Component.translatable("message.doorsurf.melted").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
            this.discard(); // derreteu: não dropa
        }
    }

    /** Mostra um texto na barra de ação do jogador. */
    public static void showActionBar(Player player, Component text) {
        //? if <26.1 {
        player.displayClientMessage(text, true);
        //?} else
        /*player.sendOverlayMessage(text);*/
    }

    private void ollie(boolean lava) {
        double speed = Math.min(this.getDeltaMovement().horizontalDistance(), 1.2);
        double vy = (0.36 + 0.22 * this.getCharge() + speed * 0.2) * (lava ? 0.7 : 1.0);
        Vec3 v = this.getDeltaMovement();
        this.setDeltaMovement(v.x, vy, v.z);
        this.startAir();
        this.chargeTicks = 0;
        this.playLocal(lava ? SoundEvents.LAVA_POP : SoundEvents.PLAYER_SPLASH, 0.4f, 1.4f);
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

    private void land(Vec3 forward, Surface surface) {
        // Aterrissou no chão comum (fora da água/lava/gelo): a porta quebra
        if (surface == Surface.GROUND) {
            this.crash();
            return;
        }

        float spinOff = Math.abs(Mth.wrapDegrees(this.spin));
        float flipOff = Math.abs(Mth.wrapDegrees(this.flip));
        float kickOff = Math.abs(Mth.wrapDegrees(this.kick));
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

            MutableComponent msg = Component.literal(String.join(" + ", parts)).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            if (this.comboCount > 1) {
                msg.append(Component.literal("  x" + this.comboCount).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            }
            msg.append(Component.literal("  +" + gained).withStyle(ChatFormatting.GREEN));

            this.meter += gained * METER_PER_POINT;
            if (this.meter >= 1f) {
                this.meter = 0f;
                this.superTurbo = SUPER_TURBO_TICKS;
                msg.append(Component.literal("  ").append(
                        Component.translatable("message.doorsurf.super_turbo").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
                this.playLocal(SoundEvents.PLAYER_LEVELUP, 0.6f, 1.6f);
            } else {
                this.playLocal(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7f, 0.9f + 0.1f * Math.min(this.comboCount, 6));
            }
            this.pendingMessage = msg;

            // aterrissagem limpa = impulso
            this.setDeltaMovement(this.getDeltaMovement().add(forward.scale(0.12 + 0.06 * parts.size())));
        }
        this.playLocal(surface == Surface.ICE ? SoundEvents.GLASS_STEP
                : this.isIron() ? SoundEvents.LAVA_POP : SoundEvents.GENERIC_SPLASH, 0.35f, 1.3f);
        this.resetTrick();
    }

    private static String multi(int n, String name) {
        return n == 1 ? name : n == 2 ? "Double " + name : n == 3 ? "Triple " + name : n + "x " + name;
    }

    private void wipeout() {
        this.pendingWipeout = true;
        this.pendingMessage = Component.translatable("message.doorsurf.wipeout").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
        this.comboCount = 0;
        this.comboTimer = 0;
        this.comboScore = 0;
        this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
        this.playLocal(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8f, 1.0f);
        Level level = this.level();
        for (int i = 0; i < 30; i++) {
            level.addParticle(this.isIron() ? ParticleTypes.LAVA : ParticleTypes.SPLASH,
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.0,
                    this.getY() + 0.3,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.0,
                    0, 0.3, 0);
        }
    }

    /** Som só para o piloto (no cliente dele; no servidor seria ignorado). */
    private void playLocal(SoundEvent sound, float volume, float pitch) {
        if (this.getControllingPassenger() instanceof Player player) {
            this.level().playSound(player, this.getX(), this.getY(), this.getZ(), sound,
                    SoundSource.PLAYERS, volume, pitch);
        }
    }

    private boolean isOnFluid() {
        double surface = this.getFluidSurface(this.ridingFluid());
        return !Double.isNaN(surface) && surface >= this.getY() - 0.2;
    }

    /** Média do "escorregadio" dos blocos sob a prancha (gelo 0.98, gelo azul 0.989, comum 0.6). */
    private float getGroundSlipperiness() {
        AABB box = this.getBoundingBox();
        double y = box.minY - 0.05;
        double[][] points = {
                {(box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2},
                {box.minX + 0.1, box.minZ + 0.1}, {box.maxX - 0.1, box.minZ + 0.1},
                {box.minX + 0.1, box.maxZ - 0.1}, {box.maxX - 0.1, box.maxZ - 0.1}};
        float total = 0f;
        int count = 0;
        for (double[] p : points) {
            BlockState state = this.level().getBlockState(BlockPos.containing(p[0], y, p[1]));
            if (!state.isAir()) {
                total += state.getBlock().getFriction();
                count++;
            }
        }
        return count == 0 ? 0.6f : total / count;
    }

    /** Altura (Y) da superfície do fluido sob a prancha, ou NaN se não houver. */
    private double getFluidSurface(TagKey<Fluid> tag) {
        AABB box = this.getBoundingBox();
        int minX = Mth.floor(box.minX);
        int maxX = Mth.ceil(box.maxX);
        int minY = Mth.floor(box.minY) - 1;
        int maxY = Mth.ceil(box.maxY) + 1;
        int minZ = Mth.floor(box.minZ);
        int maxZ = Mth.ceil(box.maxZ);
        double best = Double.NaN;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Level level = this.level();
        for (int x = minX; x < maxX; x++) {
            for (int z = minZ; z < maxZ; z++) {
                for (int y = minY; y < maxY; y++) {
                    pos.set(x, y, z);
                    FluidState fluid = level.getFluidState(pos);
                    if (fluid.is(tag)) {
                        double h = y + fluid.getHeight(level, pos);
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
    protected double getDefaultGravity() {
        return 0.0; // gravidade aplicada manualmente em updateMotion
    }

    // --------------------------------------------- interpolação (outros jogadores)

    //? if <1.21.5 {
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpXRot = xRot;
        this.lerpSteps = 10;
    }

    private void tickLerp() {
        if (this.isPhysicsAuthority()) {
            this.lerpSteps = 0;
            this.syncPacketPositionCodec(this.getX(), this.getY(), this.getZ());
        }
        if (this.lerpSteps > 0) {
            this.lerpPositionAndRotationStep(this.lerpSteps, this.lerpX, this.lerpY, this.lerpZ, this.lerpYRot, this.lerpXRot);
            this.lerpSteps--;
        }
    }
    //?} else if <26.3 {
    /*@Override
    public InterpolationHandler getInterpolation() {
        return this.interpolation;
    }

    private void tickLerp() {
        if (this.isPhysicsAuthority()) {
            this.interpolation.cancel();
            this.syncPacketPositionCodec(this.getX(), this.getY(), this.getZ());
        } else {
            this.interpolation.interpolate();
        }
    }
    *///?} else {
    /*@Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    private void tickLerp() {
        // 26.3+: o próprio jogo interpola a posição a cada tick (Entity.commonTick)
        if (this.isPhysicsAuthority()) {
            this.getInterpolation().cancel();
        }
    }
    *///?}
}
