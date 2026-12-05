package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/** Renders Player Two with the skin of whoever is looking at it. */
public class PlayerTwoRenderer extends MobRenderer<PlayerTwoEntity, PlayerTwoModel> {
    private final PlayerTwoModel wideModel;
    private final PlayerTwoModel slimModel;

    public PlayerTwoRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerTwoModel(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.model;
        this.slimModel = new PlayerTwoModel(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
        this.addLayer(new FaceLayer(this));
    }

    @Override
    public void render(PlayerTwoEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        this.model = viewerIsSlim() ? this.slimModel : this.wideModel;
        this.model.crouching = entity.isCrouching();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PlayerTwoEntity entity) {
        LocalPlayer viewer = Minecraft.getInstance().player;
        return viewer != null ? viewer.getSkinTextureLocation() : DefaultPlayerSkin.getDefaultSkin();
    }

    @Override
    protected void scale(PlayerTwoEntity entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
    }

    private static boolean viewerIsSlim() {
        LocalPlayer viewer = Minecraft.getInstance().player;
        return viewer != null && "slim".equals(viewer.getModelName());
    }
}
