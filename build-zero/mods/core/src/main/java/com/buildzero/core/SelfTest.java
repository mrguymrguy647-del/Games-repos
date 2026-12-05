package com.buildzero.core;

import com.buildzero.core.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.util.FakePlayerFactory;

/** Smoke test for CI: start the game with -Dbuildzero.selftest=true. Does nothing in normal play. */
public final class SelfTest {
    public static final boolean ENABLED = Boolean.getBoolean("buildzero.selftest");
    private static boolean started;
    private static int failures;

    public static void report(String where, Throwable error) {
        BuildZeroCore.LOGGER.error("[BuildZero] error in {}", where, error);
        if (ENABLED) {
            failures++;
        }
    }

    public static void startForPlayer(ServerPlayer player) {
        if (started) {
            return;
        }
        started = true;
        BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST starting (client)");
        Scheduler.schedule(5, () -> run(player));
    }

    public static void startOnDedicatedServer(MinecraftServer server) {
        if (started) {
            return;
        }
        started = true;
        BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST starting (dedicated server)");
        Scheduler.schedule(20, () -> {
            ServerLevel level = server.overworld();
            BlockPos spawn = level.getSharedSpawnPos();
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
            ServerPlayer fake = FakePlayerFactory.getMinecraft(level);
            fake.moveTo(spawn.getX() + 0.5D, y, spawn.getZ() + 0.5D, 0.0F, 0.0F);
            run(fake);
        });
    }

    private static void run(ServerPlayer player) {
        try {
            ServerLevel level = player.serverLevel();
            Cow cow = EntityType.COW.spawn(level, player.blockPosition().offset(3, 0, 0), MobSpawnType.NATURAL);
            boolean blocked = cow == null || !cow.isAddedToWorld() || cow.isRemoved();
            BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST natural cow spawn blocked: {}", blocked);
            if (!blocked) {
                failures++;
                cow.discard();
            }
            for (int i = 0; i < 3; i++) {
                boolean placed = Leftovers.spawn(player, true);
                BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST leftovers {} -> {}", i, placed ? "placed" : "no spot");
            }
            for (int n = 1; n <= DevLogs.count(); n++) {
                player.getInventory().add(DevLogs.book(n));
                DevLogs.markFound(player, n);
            }
            BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST next unfound log after giving all: {}", DevLogs.nextUnfound(player));
            for (int i = 0; i < 5; i++) {
                Leftovers.tickSecond(player);
            }
        } catch (RuntimeException e) {
            report("self test", e);
        }
        Scheduler.schedule(80, () -> {
            if (failures == 0) {
                BuildZeroCore.LOGGER.info("[BuildZero] SELFTEST PASSED");
            } else {
                BuildZeroCore.LOGGER.error("[BuildZero] SELFTEST FAILED with {} error(s)", failures);
            }
        });
    }

    private SelfTest() {
    }
}
