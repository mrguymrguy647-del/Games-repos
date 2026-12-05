package com.hollowhours;

import com.hollowhours.director.Director;
import com.hollowhours.entity.HollowEntity;
import com.hollowhours.fear.FearManager;
import com.hollowhours.fear.PlayerState;
import com.hollowhours.util.Scheduler;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;

/**
 * Automated smoke test used by the GitHub build: start the game with
 * -Dhollowhours.selftest=true and every scare runs once, so any crash shows up in CI
 * instead of in someone's world. Does nothing in normal play.
 */
public final class SelfTest {
    public static final boolean ENABLED = Boolean.getBoolean("hollowhours.selftest");

    private static boolean started;
    private static int failures;

    /** Logs an error. Never crashes a real game; during the self test the failure is counted. */
    public static void report(String where, Throwable error) {
        HollowHours.LOGGER.error("[HollowHours] error in {}", where, error);
        if (ENABLED) {
            failures++;
        }
    }

    public static void startForPlayer(ServerPlayer player) {
        if (started) {
            return;
        }
        started = true;
        HollowHours.LOGGER.info("[HollowHours] SELFTEST starting (client) for {}", player.getGameProfile().getName());
        Scheduler.schedule(5, () -> runAll(player, true));
    }

    public static void startOnDedicatedServer(MinecraftServer server) {
        if (started) {
            return;
        }
        started = true;
        HollowHours.LOGGER.info("[HollowHours] SELFTEST starting (dedicated server)");
        Scheduler.schedule(20, () -> {
            ServerLevel level = server.overworld();
            BlockPos spawn = level.getSharedSpawnPos();
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
            ServerPlayer fake = FakePlayerFactory.getMinecraft(level);
            fake.moveTo(spawn.getX() + 0.5D, y, spawn.getZ() + 0.5D, 0.0F, 0.0F);
            runAll(fake, false);
        });
    }

    private static void runAll(ServerPlayer player, boolean realPlayer) {
        ServerLevel level = player.serverLevel();
        try {
            level.setDayTime(18000L);
            buildTestRoom(level, player.blockPosition());
            PlayerState state = FearManager.get(player);
            FearManager.setFear(player, 100.0F);
            for (Director.Scare scare : Director.Scare.values()) {
                boolean ran = Director.run(scare, player, state, true);
                HollowHours.LOGGER.info("[HollowHours] SELFTEST scare {} -> {}", scare.id(), ran ? "ran" : "skipped");
            }
            for (HollowEntity.Mode mode : HollowEntity.Mode.values()) {
                HollowEntity hollow = HollowEntity.spawnFor(player, mode, true);
                HollowHours.LOGGER.info("[HollowHours] SELFTEST hollow {} -> {}", mode, hollow != null ? "spawned" : "no spot");
            }
            if (realPlayer) {
                // One right in front of the camera so the renderer and the glowing eyes get drawn.
                Vec3 front = player.position().add(player.getLookAngle().multiply(4.0D, 0.0D, 4.0D));
                HollowEntity.spawnAt(player, HollowEntity.Mode.WATCH, front);
            }
            for (int i = 0; i < 40; i++) {
                FearManager.tickPlayer(player);
            }
        } catch (RuntimeException e) {
            report("self test", e);
        }
        Scheduler.schedule(40, () -> {
            if (failures == 0) {
                HollowHours.LOGGER.info("[HollowHours] SELFTEST PASSED");
            } else {
                HollowHours.LOGGER.error("[HollowHours] SELFTEST FAILED with {} error(s)", failures);
            }
        });
    }

    /** A small room with a door, a chest and torches so every scare has something to work with. */
    private static void buildTestRoom(ServerLevel level, BlockPos origin) {
        BlockPos door = origin.offset(3, 0, 0);
        level.setBlock(door.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(door, Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(door.above(), Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        BlockPos chest = origin.offset(-3, 0, 0);
        level.setBlock(chest.below(), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        for (int i = -2; i <= 2; i += 2) {
            BlockPos torch = origin.offset(i, 0, -3);
            level.setBlock(torch.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(torch, Blocks.TORCH.defaultBlockState(), 3);
        }
    }

    private SelfTest() {
    }
}
