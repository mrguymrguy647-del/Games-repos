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
 * A black censor bar over its eyes. During an encounter the bar is gone and its real face is there
 * instead: cut out, too big for the head, lit in the dark, and tearing sideways like a broken video.
 */
public class FaceLayer extends RenderLayer<PlayerTwoEntity, PlayerTwoModel> {
    private static final ResourceLocation BAR = PlayerTwoMod.id("textures/entity/censor.png");
    private static final ResourceLocation[] FULL = new ResourceLocation[PlayerTwoEntity.FACE_COUNT];
    private static final ResourceLocation[] HEAD = new ResourceLocation[PlayerTwoEntity.FACE_COUNT];
    private static final int SLICES = 12;

    static {
        for (int i = 0; i < PlayerTwoEntity.FACE_COUNT; i++) {
            FULL[i] = PlayerTwoMod.id("textures/entity/faces/face_" + i + ".png");
            HEAD[i] = PlayerTwoMod.id("textures/entity/faces/head_" + i + ".png");
        }
    }

    public FaceLayer(RenderLayerParent<PlayerTwoEntity, PlayerTwoModel> parent) {
        super(parent);
    }

    /** The whole picture, used for the full-screen flash. */
    public static ResourceLocation face(int index) {
        return FULL[Math.floorMod(index, FULL.length)];
    }

    /** -1..1, changes a few times per tick: drives the tearing and shaking. */
    static float noise(int seed, int salt) {
        int h = seed * 73856093 ^ salt * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return ((h & 1023) / 1023.0F) * 2.0F - 1.0F;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, PlayerTwoEntity entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        if (entity.isRevealed()) {
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(HEAD[entity.getFace()]));
            int seed = (int) (ageInTicks * 3.0F) + entity.getId() * 31;
            float top = -10.5F;
            float bottom = 2.0F;
            for (int i = 0; i < SLICES; i++) {
                float v0 = i / (float) SLICES;
                float v1 = (i + 1) / (float) SLICES;
                float n = noise(seed, i);
                float shift = n * 0.35F + (Math.abs(n) > 0.8F ? Math.signum(n) * 1.2F : 0.0F);
                quad(poseStack, consumer, -5.0F + shift, top + (bottom - top) * v0, 5.0F + shift,
                        top + (bottom - top) * v1, -4.8F, 0.0F, v0, 1.0F, v1, LightTexture.FULL_BRIGHT);
            }
        } else {
            int t = (int) (ageInTicks / 3.0F);
            float jx = noise(t, 1) * 0.25F;
            float jy = noise(t, 2) * 0.15F;
            quad(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(BAR)),
                    -5.2F + jx, -6.2F + jy, 5.2F + jx, -2.8F + jy, -4.7F, 0.0F, 0.0F, 1.0F, 1.0F, packedLight);
        }
        poseStack.popPose();
    }

    /** A flat quad facing out of the front of the head, in model pixels (1/16 block). */
    private static void quad(PoseStack poseStack, VertexConsumer consumer, float x0, float y0, float x1, float y1,
                             float z, float u0, float v0, float u1, float v1, int light) {
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();
        float s = 1.0F / 16.0F;
        vertex(consumer, pose, normal, x1 * s, y0 * s, z * s, u1, v0, light);
        vertex(consumer, pose, normal, x0 * s, y0 * s, z * s, u0, v0, light);
        vertex(consumer, pose, normal, x0 * s, y1 * s, z * s, u0, v1, light);
        vertex(consumer, pose, normal, x1 * s, y1 * s, z * s, u1, v1, light);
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
