package com.buildzero.oldworld;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** The pale haze, the window title, and (in CI only) screenshots of both. Client only. */
@Mod.EventBusSubscriber(modid = OldWorldMod.MODID, value = Dist.CLIENT)
public final class OldWorldClient {
    public static final String WINDOW_TITLE = "Cave Game";
    private static final boolean SELFTEST = Boolean.getBoolean("buildzero.selftest");
    private static int titleFrames;
    private static int worldTicks;
    private static int ticks;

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

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (++ticks % 40 == 1) {
            mc.getWindow().setTitle(WINDOW_TITLE);
        }
        if (SELFTEST && mc.level != null && mc.player != null && mc.screen == null) {
            worldTicks++;
            if (worldTicks == 70) {
                shot(mc, "selftest_world.png");
            }
        }
    }

    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (SELFTEST && event.getScreen() instanceof TitleScreen) {
            titleFrames++;
            if (titleFrames == 1 || titleFrames % 4 == 0) {
                OldWorldMod.LOGGER.info("[OldWorld] title screen frame {}", titleFrames);
                shot(Minecraft.getInstance(), "selftest_title_" + titleFrames + ".png");
            }
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                message -> OldWorldMod.LOGGER.info("[OldWorld] {}", message.getString()));
    }

    private OldWorldClient() {
    }
}
