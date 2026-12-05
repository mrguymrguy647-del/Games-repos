package com.buildzero.oldworld;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A cold, pale haze that hangs a little closer than it should. Client only. */
@Mod.EventBusSubscriber(modid = OldWorldMod.MODID, value = Dist.CLIENT)
public final class OldWorldClient {

    private static boolean applies(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.dimension() == Level.OVERWORLD && camera.getFluidInCamera() == FogType.NONE;
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        if (!applies(event.getCamera())) {
            return;
        }
        float r = event.getRed();
        float g = event.getGreen();
        float b = event.getBlue();
        float luma = 0.299F * r + 0.587F * g + 0.114F * b;
        float t = 0.6F;
        event.setRed(Mth.lerp(t, r, Mth.clamp(luma * 0.92F, 0.0F, 1.0F)));
        event.setGreen(Mth.lerp(t, g, Mth.clamp(luma * 0.97F, 0.0F, 1.0F)));
        event.setBlue(Mth.lerp(t, b, Mth.clamp(luma * 1.08F, 0.0F, 1.0F)));
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (event.getMode() != FogRenderer.FogMode.FOG_TERRAIN || !applies(event.getCamera())) {
            return;
        }
        float far = event.getFarPlaneDistance();
        event.setNearPlaneDistance(far * 0.2F);
        event.setFarPlaneDistance(far * 0.8F);
        event.setCanceled(true);
    }

    private OldWorldClient() {
    }
}
