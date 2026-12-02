package net.doorsurf.mixin.client;

import net.doorsurf.client.SurfPose;
import net.minecraft.client.model.HumanoidModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if <1.21.2 {
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.world.entity.LivingEntity;
//?} else {
/*import net.doorsurf.client.BoardRiderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
*///?}

/** Pose de surf: em pé (não sentado), tronco inclinado, pernas abertas e braços de equilíbrio. */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin {
    //? if <1.21.2 {
    private static final String SETUP_ANIM = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V";

    @Inject(method = SETUP_ANIM, at = @At("HEAD"))
    private void doorsurf$standOnBoard(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                       float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity.getVehicle() instanceof DoorBoardEntity) {
            HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
            model.riding = false;
            model.crouching = true; // tronco inclinado para frente (com os encaixes corretos do vanilla)
        }
    }

    @Inject(method = SETUP_ANIM, at = @At("TAIL"))
    private void doorsurf$surfPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                   float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (entity.getVehicle() instanceof DoorBoardEntity board) {
            float partialTick = ageInTicks - entity.tickCount;
            SurfPose.apply((HumanoidModel<?>) (Object) this, board.getLean(partialTick), ageInTicks,
                    board.isBoosting(), board.isGrabbing());
        }
    }
    //?} else {
    /*private static final String SETUP_ANIM = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V";

    @Inject(method = SETUP_ANIM, at = @At("HEAD"))
    private void doorsurf$standOnBoard(HumanoidRenderState state, CallbackInfo ci) {
        if (((BoardRiderState) state).doorsurf$onBoard()) {
            state.isPassenger = false;
            state.isCrouching = true; // tronco inclinado para frente
        }
    }

    @Inject(method = SETUP_ANIM, at = @At("TAIL"))
    private void doorsurf$surfPose(HumanoidRenderState state, CallbackInfo ci) {
        BoardRiderState rider = (BoardRiderState) state;
        if (rider.doorsurf$onBoard()) {
            SurfPose.apply((HumanoidModel<?>) (Object) this, rider.doorsurf$lean(), state.ageInTicks,
                    rider.doorsurf$boosting(), rider.doorsurf$grabbing());
        }
    }
    *///?}
}
