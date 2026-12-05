package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import com.buildzero.playertwo.PlayerTwoMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws a black censor bar over its eyes. For a split second during an encounter, the bar is
 * replaced by one of the faces, too big for its head and lit even in total darkness.
 */
public class FaceLayer extends RenderLayer<PlayerTwoEntity, PlayerTwoModel> {
    private static final ResourceLocation BAR = PlayerTwoMod.id("textures/entity/censor.png");
    private static final ResourceLocation[] FACES = new ResourceLocation[PlayerTwoEntity.FACE_COUNT];

    static {
        for (int i = 0; i < FACES.length; i++) {
            FACES[i] = PlayerTwoMod.id("textures/entity/faces/face_" + i + ".png");
        }
    }

    public FaceLayer(RenderLayerParent<PlayerTwoEntity, PlayerTwoModel> parent) {
        super(parent);
    }

    public static ResourceLocation face(int index) {
        return FACES[Math.floorMod(index, FACES.length)];
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, PlayerTwoEntity entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        if (entity.isRevealed()) {
            quad(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(face(entity.getFace()))),
                    -5.5F, -11.0F, 5.5F, 4.0F, -4.8F, LightTexture.FULL_BRIGHT);
        } else {
            // The bar never quite sits still.
            int t = (int) (ageInTicks / 3.0F);
            float jx = ((t * 7919) % 5 - 2) * 0.12F;
            float jy = ((t * 104729) % 3 - 1) * 0.12F;
            quad(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(BAR)),
                    -5.2F + jx, -6.2F + jy, 5.2F + jx, -2.8F + jy, -4.7F, packedLight);
        }
        poseStack.popPose();
    }

    /** A flat quad facing out of the front of the head, in model pixels (1/16 block). */
    private static void quad(PoseStack poseStack, VertexConsumer consumer, float x0, float y0, float x1, float y1,
                             float z, int light) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        float s = 1.0F / 16.0F;
        vertex(consumer, pose, normal, x1 * s, y0 * s, z * s, 1.0F, 0.0F, light);
        vertex(consumer, pose, normal, x0 * s, y0 * s, z * s, 0.0F, 0.0F, light);
        vertex(consumer, pose, normal, x0 * s, y1 * s, z * s, 0.0F, 1.0F, light);
        vertex(consumer, pose, normal, x1 * s, y1 * s, z * s, 1.0F, 1.0F, light);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f pose, Matrix3f normal, float x, float y, float z,
                               float u, float v, int light) {
        consumer.vertex(pose, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(normal, 0.0F, 0.0F, -1.0F)
                .endVertex();
    }
}
