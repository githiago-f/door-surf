package net.doorsurf.mixin.client;

import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pose de surf agachada: corpo de lado na prancha (STANCE_ANGLE na entidade), tronco inclinado
 * para frente, pernas bem abertas, braço da frente (lado do bico) estendido para baixo/frente e
 * braço de trás levantado para equilíbrio. Nas curvas os braços fazem gangorra; no turbo agacha mais.
 *
 * Com o corpo virado +90°, o bico da prancha fica do lado ESQUERDO do modelo.
 */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin<T extends LivingEntity> {
    private static final String SET_ANGLES = "setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V";

    @Inject(method = SET_ANGLES, at = @At("HEAD"))
    private void doorsurf$standOnBoard(T entity, float limbAngle, float limbDistance, float animationProgress,
                                       float headYaw, float headPitch, CallbackInfo ci) {
        if (entity.getVehicle() instanceof DoorBoardEntity) {
            BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
            model.riding = false;
            model.sneaking = true; // tronco inclinado para frente (com os encaixes corretos do vanilla)
        }
    }

    @Inject(method = SET_ANGLES, at = @At("TAIL"))
    private void doorsurf$surfPose(T entity, float limbAngle, float limbDistance, float animationProgress,
                                   float headYaw, float headPitch, CallbackInfo ci) {
        if (!(entity.getVehicle() instanceof DoorBoardEntity board)) {
            return;
        }
        BipedEntityModel<?> m = (BipedEntityModel<?>) (Object) this;
        float tickDelta = animationProgress - entity.age;
        float lean = MathHelper.clamp(board.getLean(tickDelta) * 0.08f, -0.5f, 0.5f);
        float sway = MathHelper.sin(animationProgress * 0.12f) * 0.06f;
        boolean boost = board.isBoosting();
        float spread = boost ? 0.55f : 0.45f;

        // Pernas: bem abertas ao longo da prancha
        m.rightLeg.pitch = 0.0f;
        m.rightLeg.yaw = 0.0f;
        m.rightLeg.roll = spread;
        m.leftLeg.pitch = 0.0f;
        m.leftLeg.yaw = 0.0f;
        m.leftLeg.roll = -spread;

        // Braço da frente (esquerdo, lado do bico): estendido para baixo e um pouco à frente
        m.leftArm.pitch = -0.45f + sway;
        m.leftArm.yaw = 0.0f;
        m.leftArm.roll = -0.75f + lean;

        // Braço de trás (direito, lado da rabeta): levantado para equilíbrio
        m.rightArm.pitch = 0.2f - sway;
        m.rightArm.yaw = 0.0f;
        m.rightArm.roll = (boost ? 1.6f : 1.4f) + lean;

        // Tronco acompanha um pouco a curva
        m.body.roll = lean * 0.2f;

        // Grab (Ctrl no ar): pernas encolhidas, mão da frente desce até a borda da prancha
        if (board.isGrabbing()) {
            m.rightLeg.roll = 0.2f;
            m.leftLeg.roll = -0.2f;
            m.rightLeg.pitch = -0.3f;
            m.leftLeg.pitch = -0.3f;
            m.leftArm.pitch = -0.55f;
            m.leftArm.roll = -0.1f;
            m.rightArm.roll = 1.8f;
        }
    }
}
