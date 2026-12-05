package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PTConfig;
import com.buildzero.playertwo.PlayerTwoEntity;
import com.buildzero.playertwo.PlayerTwoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** If its face is revealed right in front of you, it fills the whole screen for a few frames. */
@Mod.EventBusSubscriber(modid = PlayerTwoMod.MODID, value = Dist.CLIENT)
public final class JumpscareClient {
    private static final int TEX_W = 256;
    private static final int TEX_H = 352;
    private static final Set<Integer> SEEN = new HashSet<>();
    private static int flashTicks;
    private static int face;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (flashTicks > 0) {
            flashTicks--;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !PTConfig.screenFlash()) {
            return;
        }
        for (PlayerTwoEntity two : mc.level.getEntitiesOfClass(PlayerTwoEntity.class, mc.player.getBoundingBox().inflate(7.0D))) {
            if (!two.isRevealed() || !SEEN.add(two.getId())) {
                continue;
            }
            Vec3 to = two.getEyePosition().subtract(mc.player.getEyePosition());
            if (to.lengthSqr() > 1.0E-4D && mc.player.getViewVector(1.0F).dot(to.normalize()) > 0.6D) {
                flashTicks = SelfTestShots.ENABLED ? 20 : 3;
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

    public static void renderOverlay(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        if (flashTicks <= 0) {
            return;
        }
        graphics.fill(0, 0, width, height, 0xFF000000);
        int h = height;
        int w = Math.round(h * (float) TEX_W / TEX_H);
        int x = (width - w) / 2;
        graphics.blit(FaceLayer.face(face), x, 0, w, h, 0.0F, 0.0F, TEX_W, TEX_H, TEX_W, TEX_H);
    }

    private JumpscareClient() {
    }
}
