package net.doorsurf.client;

import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/**
 * Desenha a própria porta (o item que foi usado) deitada e ampliada, como uma prancha.
 * Assim cada tipo de madeira — inclusive de outros mods — aparece com sua textura.
 * Nas manobras, gira junto com o jogador (giro/flip) e sozinha no kickflip.
 */
public class DoorBoardRenderer extends EntityRenderer<DoorBoardEntity> {
    private static final float SCALE = 1.7f;
    /** Centro de rotação das manobras: meio do corpo do jogador, acima da prancha. */
    public static final float TRICK_PIVOT = 0.73f;
    private static final float BOARD_Y = 0.08f;
    private final ItemRenderer itemRenderer;

    public DoorBoardRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
        this.itemRenderer = ctx.getItemRenderer();
        this.shadowRadius = 0.5f;
    }

    @Override
    public void render(DoorBoardEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        float spin = entity.getSpin(tickDelta);
        float flip = entity.getFlip(tickDelta);
        float kick = entity.getKick(tickDelta);

        matrices.push();
        // Quadro da prancha: +Z = frente, +X = esquerda
        matrices.translate(0.0, TRICK_PIVOT, 0.0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(spin));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(flip));
        matrices.translate(0.0, BOARD_Y - TRICK_PIVOT, 0.0);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(kick)); // kickflip: gira no eixo comprido
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180.0f));

        // leve balanço
        float roll = (float) Math.sin((entity.age + tickDelta) * 0.15) * 2.0f;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
        // deita a porta: o comprimento fica no sentido do movimento
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90.0f));
        matrices.scale(SCALE, SCALE, SCALE);
        this.itemRenderer.renderItem(entity.getDoorStack(), ModelTransformationMode.FIXED, light,
                OverlayTexture.DEFAULT_UV, matrices, vertexConsumers, entity.getWorld(), entity.getId());
        matrices.pop();
        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    @Override
    public Identifier getTexture(DoorBoardEntity entity) {
        return PlayerScreenHandler.BLOCK_ATLAS_TEXTURE;
    }
}
