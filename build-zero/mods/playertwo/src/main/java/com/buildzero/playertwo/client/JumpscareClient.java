package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PTConfig;
import com.buildzero.playertwo.PlayerTwoEntity;
import com.buildzero.playertwo.PlayerTwoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/**
 * If its face is revealed right in front of you: the face fills the screen for a few frames,
 * tearing and zooming in, and your view shakes for a moment afterwards.
 */
@Mod.EventBusSubscriber(modid = PlayerTwoMod.MODID, value = Dist.CLIENT)
public final class JumpscareClient {
    private static final int TEX_W = 256;
    private static final int TEX_H = 352;
    private static final int FLASH_TICKS = 3;
    private static final int SHAKE_TICKS = 14;
    private static final Set<Integer> SEEN = new HashSet<>();
    private static int flashTicks;
    private static int flashLength = FLASH_TICKS;
    private static int shakeTicks;
    private static int face;
    private static int clientTicks;
    /** CI screenshots only: keep the flash from covering the photo. */
    static boolean suppressFlash;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        clientTicks++;
        if (flashTicks > 0) {
            flashTicks--;
        }
        if (shakeTicks > 0) {
            shakeTicks--;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !PTConfig.screenFlash()) {
            return;
        }
        for (PlayerTwoEntity two : mc.level.getEntitiesOfClass(PlayerTwoEntity.class, mc.player.getBoundingBox().inflate(8.0D))) {
            if (!two.isRevealed() || !SEEN.add(two.getId())) {
                continue;
            }
            Vec3 to = two.getEyePosition().subtract(mc.player.getEyePosition());
            if (!suppressFlash && to.lengthSqr() > 1.0E-4D && mc.player.getViewVector(1.0F).dot(to.normalize()) > 0.6D) {
                flashLength = SelfTestShots.ENABLED ? 20 : FLASH_TICKS;
                flashTicks = flashLength;
                shakeTicks = SHAKE_TICKS;
                face = two.getFace();
                if (SelfTestShots.ENABLED) {
                    SelfTestShots.onFlash();
                }
            }
        }
        if (SEEN.size() > 256) {
            SEEN.clear();
        }
        if (SelfTestShots.ENABLED) {
            SelfTestShots.tick(mc);
        }
    }

    /** The view jerks around for a moment after the flash. */
    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTicks <= 0) {
            return;
        }
        float strength = 4.0F * shakeTicks / SHAKE_TICKS;
        double t = clientTicks + event.getPartialTick();
        event.setYaw(event.getYaw() + (float) Math.sin(t * 9.1D) * strength);
        event.setPitch(event.getPitch() + (float) Math.cos(t * 7.3D) * strength * 0.7F);
        event.setRoll(event.getRoll() + (float) Math.sin(t * 5.7D) * strength * 1.4F);
    }

    public static void renderOverlay(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        if (flashTicks <= 0) {
            return;
        }
        graphics.fill(0, 0, width, height, 0xFF000000);
        float progress = 1.0F - (flashTicks - partialTick) / flashLength;
        float zoom = 1.0F + 0.18F * Math.max(0.0F, Math.min(1.0F, progress));
        int h = Math.round(height * zoom);
        int w = Math.round(h * (float) TEX_W / TEX_H);
        int x = (width - w) / 2;
        int y = (height - h) / 2;
        int slices = 14;
        int seed = clientTicks * 7 + (int) (partialTick * 4.0F);
        for (int i = 0; i < slices; i++) {
            int sy0 = y + h * i / slices;
            int sy1 = y + h * (i + 1) / slices;
            int ty0 = TEX_H * i / slices;
            int ty1 = TEX_H * (i + 1) / slices;
            float n = FaceLayer.noise(seed, i + 40);
            int shift = Math.round(n * w * 0.015F + (Math.abs(n) > 0.75F ? Math.signum(n) * w * 0.06F : 0.0F));
            graphics.blit(FaceLayer.face(face), x + shift, sy0, w, sy1 - sy0, 0.0F, ty0, TEX_W, ty1 - ty0, TEX_W, TEX_H);
        }
    }

    private JumpscareClient() {
    }
}
