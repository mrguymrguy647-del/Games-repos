package com.hollowhours.client;

import com.hollowhours.HollowHours;
import com.hollowhours.entity.HollowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** A stretched, pitch-black humanoid with no shadow and glowing eyes. */
public class HollowRenderer extends HumanoidMobRenderer<HollowEntity, HumanoidModel<HollowEntity>> {
    private static final ResourceLocation TEXTURE = HollowHours.id("textures/entity/hollow.png");

    public HollowRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.0F);
        this.addLayer(new HollowEyesLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(HollowEntity entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(HollowEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.85F, 1.45F, 0.85F);
    }
}
