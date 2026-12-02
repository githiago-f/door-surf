package net.doorsurf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * Pose de surf e rotação das manobras, compartilhadas por todas as versões do Minecraft.
 * Os mixins de cada versão só coletam os dados (que mudaram de lugar entre versões) e chamam aqui.
 *
 * Com o corpo virado +90°, o bico da prancha fica do lado ESQUERDO do modelo.
 */
public final class SurfPose {
    private SurfPose() {
    }

    /**
     * Pose agachada: pernas bem abertas, braço da frente estendido para baixo, braço de trás levantado.
     * Nas curvas os braços fazem gangorra; no turbo agacha mais; no grab encolhe e segura a borda.
     */
    public static void apply(HumanoidModel<?> m, float leanDegPerTick, float ageInTicks, boolean boost, boolean grab) {
        float lean = Mth.clamp(leanDegPerTick * 0.08f, -0.5f, 0.5f);
        float sway = Mth.sin(ageInTicks * 0.12f) * 0.06f;
        float spread = boost ? 0.55f : 0.45f;

        // Pernas: bem abertas ao longo da prancha
        m.rightLeg.xRot = 0.0f;
        m.rightLeg.yRot = 0.0f;
        m.rightLeg.zRot = spread;
        m.leftLeg.xRot = 0.0f;
        m.leftLeg.yRot = 0.0f;
        m.leftLeg.zRot = -spread;

        // Braço da frente (esquerdo, lado do bico): estendido para baixo e um pouco à frente
        m.leftArm.xRot = -0.45f + sway;
        m.leftArm.yRot = 0.0f;
        m.leftArm.zRot = -0.75f + lean;

        // Braço de trás (direito, lado da rabeta): levantado para equilíbrio
        m.rightArm.xRot = 0.2f - sway;
        m.rightArm.yRot = 0.0f;
        m.rightArm.zRot = (boost ? 1.6f : 1.4f) + lean;

        // Tronco acompanha um pouco a curva
        m.body.zRot = lean * 0.2f;

        // Grab (Ctrl no ar): pernas encolhidas, mão da frente desce até a borda da prancha
        if (grab) {
            m.rightLeg.zRot = 0.2f;
            m.leftLeg.zRot = -0.2f;
            m.rightLeg.xRot = -0.3f;
            m.leftLeg.xRot = -0.3f;
            m.leftArm.xRot = -0.55f;
            m.leftArm.zRot = -0.1f;
            m.rightArm.zRot = 1.8f;
        }
    }

    /** Gira o jogador junto com a prancha nos giros e flips (mesmo centro de rotação da prancha). */
    public static void applyRiderRotation(PoseStack poseStack, float boardYaw, float spin, float flip) {
        if (spin == 0f && flip == 0f) {
            return;
        }
        // pés do jogador ficam ~0.13 acima da origem da prancha
        float pivot = DoorBoardRenderer.TRICK_PIVOT - 0.13f;
        poseStack.translate(0.0, pivot, 0.0);
        rotate(poseStack, Axis.YP.rotationDegrees(-boardYaw));
        rotate(poseStack, Axis.YP.rotationDegrees(spin));
        rotate(poseStack, Axis.XP.rotationDegrees(flip));
        rotate(poseStack, Axis.YP.rotationDegrees(boardYaw));
        poseStack.translate(0.0, -pivot, 0.0);
    }

    /** Aplica uma rotação (a 26.3 trocou PoseStack.mulPose(Quaternionf) por rotate). */
    public static void rotate(PoseStack poseStack, Quaternionf rotation) {
        //? if <26.3 {
        poseStack.mulPose(rotation);
        //?} else
        /*poseStack.rotate(rotation);*/
    }
}
