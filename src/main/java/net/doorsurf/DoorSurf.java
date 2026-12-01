package net.doorsurf;

import net.doorsurf.entity.DoorBoardEntity;
import net.doorsurf.network.BreakBoardPayload;
import net.doorsurf.network.TrickStatePayload;
import net.doorsurf.network.WipeoutPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;

public class DoorSurf implements ModInitializer {
    public static final String MOD_ID = "doorsurf";

    public static final EntityType<DoorBoardEntity> DOOR_BOARD = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(MOD_ID, "door_board"),
            EntityType.Builder.<DoorBoardEntity>create(DoorBoardEntity::new, SpawnGroup.MISC)
                    .dimensions(1.2f, 0.25f)
                    .maxTrackingRange(10)
                    .build("door_board"));

    public static final Identifier DOOR_RIDE_ID = Identifier.of(MOD_ID, "music.door_ride");
    public static final SoundEvent DOOR_RIDE_MUSIC =
            Registry.register(Registries.SOUND_EVENT, DOOR_RIDE_ID, SoundEvent.of(DOOR_RIDE_ID));

    @Override
    public void onInitialize() {
        UseItemCallback.EVENT.register(DoorSurf::onUseItem);
        UseBlockCallback.EVENT.register(DoorSurf::onUseBlock);

        PayloadTypeRegistry.playC2S().register(TrickStatePayload.ID, TrickStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(WipeoutPayload.ID, WipeoutPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BreakBoardPayload.ID, BreakBoardPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(TrickStatePayload.ID, (payload, context) -> {
            DoorBoardEntity board = riddenBoard(context.player(), payload.entityId());
            if (board != null) {
                board.setSyncedTrickState(payload.spin(), payload.flip(), payload.kick(), payload.grab());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(WipeoutPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            DoorBoardEntity board = riddenBoard(player, payload.entityId());
            if (board != null) {
                board.setSyncedTrickState(0f, 0f, 0f, false);
                player.stopRiding();
                Vec3d look = Vec3d.fromPolar(0, board.getYaw());
                player.setVelocity(look.x * 0.4, 0.3, look.z * 0.4);
                player.velocityModified = true;
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(BreakBoardPayload.ID, (payload, context) -> {
            DoorBoardEntity board = riddenBoard(context.player(), payload.entityId());
            if (board != null) {
                board.breakBoard(true);
            }
        });
    }

    /** A prancha com esse id, só se o jogador for quem está pilotando (evita pacotes forjados). */
    private static DoorBoardEntity riddenBoard(ServerPlayerEntity player, int entityId) {
        Entity e = player.getWorld().getEntityById(entityId);
        if (e instanceof DoorBoardEntity board && board.getControllingPassenger() == player) {
            return board;
        }
        return null;
    }

    private static boolean isWoodenDoor(ItemStack stack) {
        return stack.isIn(ItemTags.WOODEN_DOORS);
    }

    private static boolean isIronDoor(ItemStack stack) {
        return stack.isOf(Items.IRON_DOOR);
    }

    /**
     * Clique direito mirando a superfície do fluido coloca a prancha:
     * porta de madeira → água, porta de ferro → lava.
     * Submerso, ou mirando um bloco sólido, a porta se comporta normalmente.
     */
    private static TypedActionResult<ItemStack> onUseItem(PlayerEntity player, World world, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        boolean wooden = isWoodenDoor(stack);
        boolean iron = isIronDoor(stack);
        if (!(wooden || iron) || player.isSpectator()) {
            return TypedActionResult.pass(stack);
        }
        TagKey<Fluid> fluid = iron ? FluidTags.LAVA : FluidTags.WATER;
        if (player.isSubmergedIn(fluid)) {
            return TypedActionResult.pass(stack);
        }

        Vec3d eye = player.getEyePos();
        Vec3d end = eye.add(player.getRotationVec(1.0f).multiply(5.0));
        BlockHitResult hit = world.raycast(new RaycastContext(
                eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return TypedActionResult.pass(stack);
        }

        BlockPos pos = hit.getBlockPos();
        // Precisa ser o fluido certo com a superfície exposta (o bloco acima não é o mesmo fluido).
        if (!world.getFluidState(pos).isIn(fluid) || world.getFluidState(pos.up()).isIn(fluid)) {
            return TypedActionResult.pass(stack);
        }

        Vec3d at = hit.getPos();
        ActionResult result = spawnBoard(player, world, stack, at.x, pos.getY() + 0.9, at.z, iron);
        return result.isAccepted() ? TypedActionResult.success(stack, world.isClient) : TypedActionResult.fail(stack);
    }

    /**
     * Clique direito com uma porta em cima de gelo coloca a prancha (como o barco).
     * Shift + clique direito coloca a porta normalmente.
     */
    private static ActionResult onUseBlock(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
        ItemStack stack = player.getStackInHand(hand);
        if (player.isSneaking() || player.isSpectator() || !(isWoodenDoor(stack) || isIronDoor(stack))) {
            return ActionResult.PASS;
        }
        if (hit.getSide() != Direction.UP || !world.getBlockState(hit.getBlockPos()).isIn(BlockTags.ICE)) {
            return ActionResult.PASS;
        }
        Vec3d at = hit.getPos();
        return spawnBoard(player, world, stack, at.x, at.y, at.z, isIronDoor(stack));
    }

    private static ActionResult spawnBoard(PlayerEntity player, World world, ItemStack stack,
                                           double x, double y, double z, boolean iron) {
        DoorBoardEntity board = new DoorBoardEntity(DOOR_BOARD, world);
        board.refreshPositionAndAngles(x, y, z, player.getYaw(), 0.0f);
        board.setDoorStack(stack.copyWithCount(1));
        if (!world.isSpaceEmpty(board, board.getBoundingBox())) {
            return ActionResult.FAIL;
        }
        if (!world.isClient) {
            world.spawnEntity(board);
            SoundEvent sound = iron ? SoundEvents.BLOCK_LAVA_POP : SoundEvents.ENTITY_GENERIC_SPLASH;
            world.playSound(null, x, y, z, sound, SoundCategory.PLAYERS, 0.5f, 1.2f);
            world.emitGameEvent(player, GameEvent.ENTITY_PLACE, new Vec3d(x, y, z));
            stack.decrementUnlessCreative(1, player);
        }
        return world.isClient ? ActionResult.SUCCESS : ActionResult.CONSUME;
    }
}
