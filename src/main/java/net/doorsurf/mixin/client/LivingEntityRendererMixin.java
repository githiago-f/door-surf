package net.doorsurf.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.doorsurf.client.SurfPose;
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >=1.21.2 {
/*import net.doorsurf.client.BoardRiderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
*///?}

/** Gira o jogador junto com a prancha nos giros e flips (e, na 1.21.2+, coleta os dados da prancha). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity> {
    //? if <1.21.2 {
    @Inject(method = "setupRotations", at = @At("HEAD"))
    private void doorsurf$trickRotation(T entity, PoseStack poseStack, float bob, float bodyYaw,
                                        float partialTick, float scale, CallbackInfo ci) {
        if (entity.getVehicle() instanceof DoorBoardEntity board) {
            SurfPose.applyRiderRotation(poseStack, board.getViewYRot(partialTick),
                    board.getSpin(partialTick), board.getFlip(partialTick));
        }
    }
    //?} else {
    /*@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V",
            at = @At("TAIL"))
    private void doorsurf$collectBoard(LivingEntity entity, LivingEntityRenderState state, float partialTick, CallbackInfo ci) {
        BoardRiderState rider = (BoardRiderState) state;
        if (entity.getVehicle() instanceof DoorBoardEntity board) {
            rider.doorsurf$set(true, board.getViewYRot(partialTick), board.getSpin(partialTick), board.getFlip(partialTick),
                    board.getLean(partialTick), board.isBoosting(), board.isGrabbing());
        } else if (rider.doorsurf$onBoard()) {
            rider.doorsurf$set(false, 0f, 0f, 0f, 0f, false, false);
        }
    }

    @Inject(method = "setupRotations", at = @At("HEAD"))
    private void doorsurf$trickRotation(LivingEntityRenderState state, PoseStack poseStack, float bodyRot, float scale,
                                        CallbackInfo ci) {
        BoardRiderState rider = (BoardRiderState) state;
        if (rider.doorsurf$onBoard()) {
            SurfPose.applyRiderRotation(poseStack, rider.doorsurf$boardYaw(), rider.doorsurf$spin(), rider.doorsurf$flip());
        }
    }
    *///?}
}
