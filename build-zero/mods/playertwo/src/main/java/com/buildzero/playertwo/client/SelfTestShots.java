package com.buildzero.playertwo.client;

import com.buildzero.playertwo.PlayerTwoEntity;
import com.buildzero.playertwo.PlayerTwoMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.phys.Vec3;

/** CI only (-Dbuildzero.selftest=true): saves screenshots of Player Two so the build can be checked by eye. */
final class SelfTestShots {
    static final boolean ENABLED = Boolean.getBoolean("buildzero.selftest");
    private static int flashShotIn = -1;
    private static int faceShotIn = -1;
    private static boolean censorShot;

    static void onFlash() {
        if (flashShotIn < 0 && faceShotIn < 0) {
            flashShotIn = 10;
            faceShotIn = 45;
        }
    }

    static void tick(Minecraft mc) {
        if (flashShotIn > 0 && --flashShotIn == 0) {
            shot(mc, "selftest_flash.png");
        }
        if (faceShotIn > 0 && --faceShotIn == 0) {
            shot(mc, "selftest_face.png");
        }
        if (!censorShot && mc.player != null && mc.level != null) {
            for (PlayerTwoEntity two : mc.level.getEntitiesOfClass(PlayerTwoEntity.class, mc.player.getBoundingBox().inflate(12.0D))) {
                Vec3 to = two.getEyePosition().subtract(mc.player.getEyePosition());
                if (!two.isRevealed() && to.lengthSqr() > 1.0D && mc.player.getViewVector(1.0F).dot(to.normalize()) > 0.9D) {
                    censorShot = true;
                    shot(mc, "selftest_censor.png");
                    break;
                }
            }
        }
    }

    private static void shot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, name, mc.getMainRenderTarget(),
                message -> PlayerTwoMod.LOGGER.info("[PlayerTwo] {}", message.getString()));
    }

    private SelfTestShots() {
    }
}
