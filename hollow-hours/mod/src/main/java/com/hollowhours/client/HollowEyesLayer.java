package com.hollowhours.client;

import com.hollowhours.HollowHours;
import com.hollowhours.entity.HollowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Full-bright eyes: you see them in total darkness. They turn red when it hunts. */
public class HollowEyesLayer extends RenderLayer<HollowEntity, HumanoidModel<HollowEntity>> {
    private static final RenderType WHITE_EYES = RenderType.eyes(HollowHours.id("textures/entity/hollow_eyes.png"));
    private static final RenderType RED_EYES = RenderType.eyes(HollowHours.id("textures/entity/hollow_eyes_red.png"));

    public HollowEyesLayer(RenderLayerParent<HollowEntity, HumanoidModel<HollowEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, HollowEntity entity,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        VertexConsumer consumer = buffer.getBuffer(entity.isChasing() ? RED_EYES : WHITE_EYES);
        this.getParentModel().renderToBuffer(poseStack, consumer, 15728640, OverlayTexture.NO_OVERLAY,
                1.0F, 1.0F, 1.0F, 1.0F);
    }
}
