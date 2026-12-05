package com.buildzero.playertwo;

import com.buildzero.playertwo.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;

/** Smoke test for CI: start the game with -Dbuildzero.selftest=true. Does nothing in normal play. */
public final class SelfTest {
    public static final boolean ENABLED = Boolean.getBoolean("buildzero.selftest");
    private static boolean started;
    private static int failures;

    public static void report(String where, Throwable error) {
        PlayerTwoMod.LOGGER.error("[PlayerTwo] error in {}", where, error);
        if (ENABLED) {
            failures++;
        }
    }

    public static void startForPlayer(ServerPlayer player) {
        if (started) {
            return;
        }
        started = true;
        PlayerTwoMod.LOGGER.info("[PlayerTwo] SELFTEST starting (client)");
        Scheduler.schedule(10, () -> run(player, true));
    }

    public static void startOnDedicatedServer(MinecraftServer server) {
        if (started) {
            return;
        }
        started = true;
        PlayerTwoMod.LOGGER.info("[PlayerTwo] SELFTEST starting (dedicated server)");
        Scheduler.schedule(20, () -> {
            ServerLevel level = server.overworld();
            BlockPos spawn = level.getSharedSpawnPos();
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
            ServerPlayer fake = FakePlayerFactory.getMinecraft(level);
            fake.moveTo(spawn.getX() + 0.5D, y, spawn.getZ() + 0.5D, 0.0F, 0.0F);
            run(fake, false);
        });
    }

    private static void run(ServerPlayer player, boolean realPlayer) {
        try {
            for (PlayerTwoEntity.Mode mode : PlayerTwoEntity.Mode.values()) {
                PlayerTwoEntity two = PlayerTwoEntity.spawnFor(player, mode, true);
                PlayerTwoMod.LOGGER.info("[PlayerTwo] SELFTEST mode {} -> {}", mode, two != null ? "spawned" : "no spot");
            }
            if (realPlayer) {
                // One revealed right behind the player, to run the encounter code without blocking the camera.
                // (The client takes the posed photos itself once the world is on screen.)
                Vec3 behind = player.position().add(player.getLookAngle().multiply(-3.0D, 0.0D, -3.0D));
                PlayerTwoEntity two = PlayerTwoEntity.spawnAt(player, PlayerTwoEntity.Mode.BEHIND, behind);
                if (two != null) {
                    two.encounter(player);
                }
            }
            for (int i = 0; i < 25; i++) {
                Stalker.tickSecond(player);
            }
        } catch (RuntimeException e) {
            report("self test", e);
        }
        Scheduler.schedule(60, () -> {
            if (failures == 0) {
                PlayerTwoMod.LOGGER.info("[PlayerTwo] SELFTEST PASSED");
            } else {
                PlayerTwoMod.LOGGER.error("[PlayerTwo] SELFTEST FAILED with {} error(s)", failures);
            }
        });
    }

    private SelfTest() {
    }
}
