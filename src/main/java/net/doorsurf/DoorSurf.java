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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
//? if <1.21.2 {
import net.minecraft.world.InteractionResultHolder;
//?} else {
/*import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
*///?}

public class DoorSurf implements ModInitializer {
    public static final String MOD_ID = "doorsurf";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    public static final EntityType<DoorBoardEntity> DOOR_BOARD = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            id("door_board"),
            EntityType.Builder.<DoorBoardEntity>of(DoorBoardEntity::new, MobCategory.MISC)
                    .sized(1.2f, 0.25f)
                    .clientTrackingRange(10)
                    //? if <1.21.2 {
                    .build("door_board"));
                    //?} else
                    /*.build(ResourceKey.create(Registries.ENTITY_TYPE, id("door_board"))));*/

    public static final SoundEvent DOOR_RIDE_MUSIC = Registry.register(
            BuiltInRegistries.SOUND_EVENT, id("music.door_ride"),
            SoundEvent.createVariableRangeEvent(id("music.door_ride")));

    @Override
    public void onInitialize() {
        UseItemCallback.EVENT.register(DoorSurf::onUseItem);
        UseBlockCallback.EVENT.register(DoorSurf::onUseBlock);

        //? if <26.1 {
        var serverbound = PayloadTypeRegistry.playC2S();
        //?} else
        /*var serverbound = PayloadTypeRegistry.serverboundPlay();*/
        serverbound.register(TrickStatePayload.TYPE, TrickStatePayload.CODEC);
        serverbound.register(WipeoutPayload.TYPE, WipeoutPayload.CODEC);
        serverbound.register(BreakBoardPayload.TYPE, BreakBoardPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(TrickStatePayload.TYPE, (payload, context) -> {
            DoorBoardEntity board = riddenBoard(context.player(), payload.entityId());
            if (board != null) {
                board.setSyncedTrickState(payload.spin(), payload.flip(), payload.kick(), payload.grab());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(WipeoutPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            DoorBoardEntity board = riddenBoard(player, payload.entityId());
            if (board != null) {
                board.setSyncedTrickState(0f, 0f, 0f, false);
                player.stopRiding();
                Vec3 look = Vec3.directionFromRotation(0, board.getYRot());
                player.setDeltaMovement(look.x * 0.4, 0.3, look.z * 0.4);
                //? if <26.3 {
                player.hurtMarked = true;
                //?} else
                /*player.syncVelocity = true;*/
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(BreakBoardPayload.TYPE, (payload, context) -> {
            DoorBoardEntity board = riddenBoard(context.player(), payload.entityId());
            if (board != null) {
                board.breakBoard(true);
            }
        });
    }

    /** A prancha com esse id, só se o jogador for quem está pilotando (evita pacotes forjados). */
    private static DoorBoardEntity riddenBoard(ServerPlayer player, int entityId) {
        Entity e = player.level().getEntity(entityId);
        if (e instanceof DoorBoardEntity board && board.getControllingPassenger() == player) {
            return board;
        }
        return null;
    }

    private static boolean isWoodenDoor(ItemStack stack) {
        return stack.is(ItemTags.WOODEN_DOORS);
    }

    private static boolean isIronDoor(ItemStack stack) {
        return stack.is(Items.IRON_DOOR);
    }

    /**
     * Clique direito mirando a superfície do fluido coloca a prancha:
     * porta de madeira → água, porta de ferro → lava.
     * Submerso, ou mirando um bloco sólido, a porta se comporta normalmente.
     */
    //? if <1.21.2 {
    private static InteractionResultHolder<ItemStack> onUseItem(Player player, Level level, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        InteractionResult result = tryPlaceOnFluid(player, level, stack);
        return result.consumesAction() ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide())
                : result == InteractionResult.FAIL ? InteractionResultHolder.fail(stack) : InteractionResultHolder.pass(stack);
    }
    //?} else {
    /*private static InteractionResult onUseItem(Player player, Level level, InteractionHand hand) {
        return tryPlaceOnFluid(player, level, player.getItemInHand(hand));
    }
    *///?}

    private static InteractionResult tryPlaceOnFluid(Player player, Level level, ItemStack stack) {
        boolean wooden = isWoodenDoor(stack);
        boolean iron = isIronDoor(stack);
        if (!(wooden || iron) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        TagKey<Fluid> fluid = iron ? FluidTags.LAVA : FluidTags.WATER;
        if (player.isEyeInFluid(fluid)) {
            return InteractionResult.PASS;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0f).scale(5.0));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.PASS;
        }

        BlockPos pos = hit.getBlockPos();
        // Precisa ser o fluido certo com a superfície exposta (o bloco acima não é o mesmo fluido).
        if (!level.getFluidState(pos).is(fluid) || level.getFluidState(pos.above()).is(fluid)) {
            return InteractionResult.PASS;
        }
        Vec3 at = hit.getLocation();
        return spawnBoard(player, level, stack, at.x, pos.getY() + 0.9, at.z, iron);
    }

    /**
     * Clique direito com uma porta em cima de gelo coloca a prancha (como o barco).
     * Shift + clique direito coloca a porta normalmente.
     */
    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown() || player.isSpectator() || !(isWoodenDoor(stack) || isIronDoor(stack))) {
            return InteractionResult.PASS;
        }
        if (hit.getDirection() != Direction.UP || !level.getBlockState(hit.getBlockPos()).is(BlockTags.ICE)) {
            return InteractionResult.PASS;
        }
        Vec3 at = hit.getLocation();
        return spawnBoard(player, level, stack, at.x, at.y, at.z, isIronDoor(stack));
    }

    private static InteractionResult spawnBoard(Player player, Level level, ItemStack stack,
                                                double x, double y, double z, boolean iron) {
        DoorBoardEntity board = new DoorBoardEntity(DOOR_BOARD, level);
        board.setPos(x, y, z);
        board.setYRot(player.getYRot());
        board.yRotO = player.getYRot();
        board.setDoorStack(stack.copyWithCount(1));
        if (!level.noCollision(board, board.getBoundingBox())) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide()) {
            level.addFreshEntity(board);
            SoundEvent sound = iron ? SoundEvents.LAVA_POP : SoundEvents.GENERIC_SPLASH;
            level.playSound(null, x, y, z, sound, SoundSource.PLAYERS, 0.5f, 1.2f);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, new Vec3(x, y, z));
            stack.consume(1, player);
        }
        //? if <1.21.2 {
        return InteractionResult.sidedSuccess(level.isClientSide());
        //?} else
        /*return InteractionResult.SUCCESS;*/
    }
}
