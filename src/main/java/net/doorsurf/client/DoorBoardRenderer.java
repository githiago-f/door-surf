package net.doorsurf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
//? if <1.21.9 {
import net.minecraft.client.renderer.MultiBufferSource;
//?} else {
/*import net.minecraft.client.renderer.SubmitNodeCollector;
*///?}
//? if >=1.21.9 && <26.1 {
/*import net.minecraft.client.renderer.state.CameraRenderState;
*///?} else if >=26.1 {
/*import net.minecraft.client.renderer.state.level.CameraRenderState;
*///?}
//? if <1.21.2 {
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
//?} else if <1.21.4 {
/*import net.minecraft.client.renderer.entity.ItemRenderer;
*///?} else {
/*import net.minecraft.client.renderer.item.ItemModelResolver;
*///?}

/**
 * Desenha a própria porta (o item que foi usado) deitada e ampliada, como uma prancha.
 * Assim cada tipo de madeira — inclusive de outros mods — aparece com sua textura.
 * Nas manobras, gira junto com o jogador (giro/flip) e sozinha no kickflip.
 */
//? if <1.21.2 {
public class DoorBoardRenderer extends EntityRenderer<DoorBoardEntity> {
//?} else
/*public class DoorBoardRenderer extends EntityRenderer<DoorBoardEntity, DoorBoardRenderState> {*/
    private static final float SCALE = 1.7f;
    /** Centro de rotação das manobras: meio do corpo do jogador, acima da prancha. */
    public static final float TRICK_PIVOT = 0.73f;
    private static final float BOARD_Y = 0.08f;
    //? if <1.21.4 {
    private final ItemRenderer itemRenderer;
    //?} else
    /*private final ItemModelResolver itemModelResolver;*/

    public DoorBoardRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        //? if <1.21.4 {
        this.itemRenderer = ctx.getItemRenderer();
        //?} else
        /*this.itemModelResolver = ctx.getItemModelResolver();*/
        this.shadowRadius = 0.5f;
    }

    //? if <1.21.2 {
    @Override
    public void render(DoorBoardEntity entity, float yaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        applyBoardTransform(poseStack, yaw, entity.getSpin(partialTick), entity.getFlip(partialTick),
                entity.getKick(partialTick), entity.tickCount + partialTick);
        this.itemRenderer.renderStatic(entity.getDoorStack(), ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, poseStack, buffers, entity.level(), entity.getId());
        poseStack.popPose();
        super.render(entity, yaw, partialTick, poseStack, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(DoorBoardEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
    //?} else {
    /*@Override
    public DoorBoardRenderState createRenderState() {
        return new DoorBoardRenderState();
    }

    @Override
    public void extractRenderState(DoorBoardEntity entity, DoorBoardRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getViewYRot(partialTick);
        state.spin = entity.getSpin(partialTick);
        state.flip = entity.getFlip(partialTick);
        state.kick = entity.getKick(partialTick);
        //? if <1.21.4 {
        /^state.stack = entity.getDoorStack();
        ^///?} else if <1.21.5 {
        /^this.itemModelResolver.updateForTopItem(state.item, entity.getDoorStack(), ItemDisplayContext.FIXED,
                false, entity.level(), null, entity.getId());
        ^///?} else
        this.itemModelResolver.updateForTopItem(state.item, entity.getDoorStack(), ItemDisplayContext.FIXED, entity.level(), null, entity.getId());
    }

    //? if <1.21.9 {
    @Override
    public void render(DoorBoardRenderState state, PoseStack poseStack, MultiBufferSource buffers, int light) {
        poseStack.pushPose();
        applyBoardTransform(poseStack, state.yRot, state.spin, state.flip, state.kick, state.ageInTicks);
        //? if <1.21.4 {
        /^this.itemRenderer.renderStatic(state.stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                poseStack, buffers, null, 0);
        ^///?} else
        state.item.render(poseStack, buffers, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(state, poseStack, buffers, light);
    }
    //?} else {
    /^@Override
    public void submit(DoorBoardRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        applyBoardTransform(poseStack, state.yRot, state.spin, state.flip, state.kick, state.ageInTicks);
        state.item.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
    ^///?}
    *///?}

    /** Posiciona a porta deitada, aplicando as rotações das manobras. */
    static void applyBoardTransform(PoseStack poseStack, float yaw, float spin, float flip, float kick, float age) {
        // Quadro da prancha: +Z = frente, +X = esquerda
        poseStack.translate(0.0, TRICK_PIVOT, 0.0);
        SurfPose.rotate(poseStack,Axis.YP.rotationDegrees(-yaw));
        SurfPose.rotate(poseStack,Axis.YP.rotationDegrees(spin));
        SurfPose.rotate(poseStack,Axis.XP.rotationDegrees(flip));
        poseStack.translate(0.0, BOARD_Y - TRICK_PIVOT, 0.0);
        SurfPose.rotate(poseStack,Axis.ZP.rotationDegrees(kick)); // kickflip: gira no eixo comprido
        SurfPose.rotate(poseStack,Axis.YP.rotationDegrees(180.0f));
        // leve balanço
        SurfPose.rotate(poseStack,Axis.ZP.rotationDegrees((float) Math.sin(age * 0.15) * 2.0f));
        // deita a porta: o comprimento fica no sentido do movimento
        SurfPose.rotate(poseStack,Axis.XP.rotationDegrees(90.0f));
        poseStack.scale(SCALE, SCALE, SCALE);
    }
}
