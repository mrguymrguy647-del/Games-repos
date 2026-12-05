package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import com.buildzero.playertwo.PlayerTwoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * CI only (-Dbuildzero.selftest=true). Once the world is actually on screen, puts Player Two in front
 * of the camera, photographs it with its censor bar, reveals it, and photographs the face.
 */
final class SelfTestShots {
    static final boolean ENABLED = Boolean.getBoolean("buildzero.selftest");
    private static int flashShotIn = -1;
    private static int worldTicks;
    private static int step;
    private static int timer;
    private static volatile PlayerTwoEntity model;

    static void onFlash() {
        if (flashShotIn < 0) {
            flashShotIn = 2;
        }
    }

    static void tick(Minecraft mc) {
        if (flashShotIn > 0 && --flashShotIn == 0) {
            shot(mc, "selftest_flash.png");
        }
        if (mc.level == null || mc.player == null || mc.screen != null) {
            return;
        }
        worldTicks++;
        if (step == 0 && worldTicks == 25) {
            step = 1;
            timer = 14;
            JumpscareClient.suppressFlash = true;
            onServer(mc, false);
        } else if (step == 1 && --timer == 0) {
            shot(mc, "selftest_censor.png");
            onServer(mc, true);
            step = 2;
            timer = 8;
        } else if (step == 2 && --timer == 0) {
            shot(mc, "selftest_face.png");
            step = 3;
        }
    }

    private static void onServer(Minecraft mc, boolean reveal) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null || mc.player == null) {
            return;
        }
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                return;
            }
            if (!reveal) {
                Vec3 look = player.getLookAngle();
                Vec3 front = player.position().add(look.x * 3.2D, 0.0D, look.z * 3.2D);
                model = PlayerTwoEntity.spawnAt(player, PlayerTwoEntity.Mode.WATCH, front);
                if (model != null) {
                    model.setPosing(true);
                }
            } else if (model != null) {
                model.encounter(player, 60);
            }
        });
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                message -> PlayerTwoMod.LOGGER.info("[PlayerTwo] {}", message.getString()));
    }

    private SelfTestShots() {
    }
}
