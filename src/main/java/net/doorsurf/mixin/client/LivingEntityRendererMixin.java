package net.doorsurf.mixin.client;

import net.doorsurf.client.DoorBoardRenderer;
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gira o jogador junto com a prancha nos giros e flips (mesmo centro de rotação da prancha). */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity> {
    @Inject(method = "setupTransforms", at = @At("HEAD"))
    private void doorsurf$trickRotation(T entity, MatrixStack matrices, float animationProgress, float bodyYaw,
                                        float tickDelta, float scale, CallbackInfo ci) {
        if (!(entity.getVehicle() instanceof DoorBoardEntity board)) {
            return;
        }
        float spin = board.getSpin(tickDelta);
        float flip = board.getFlip(tickDelta);
        if (spin == 0f && flip == 0f) {
            return;
        }
        // pés do jogador ficam ~0.13 acima da origem da prancha
        float pivot = DoorBoardRenderer.TRICK_PIVOT - 0.13f;
        float yaw = board.getYaw(tickDelta);
        matrices.translate(0.0, pivot, 0.0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(flip));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
        matrices.translate(0.0, -pivot, 0.0);
    }
}
