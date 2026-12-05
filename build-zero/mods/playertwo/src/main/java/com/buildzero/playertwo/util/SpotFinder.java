package com.buildzero.playertwo.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Finds places where something tall can stand, and blocks near a player. */
public final class SpotFinder {

    /** Searches up and down from baseY for a floor with {@code height} free blocks above it. */
    @Nullable
    public static BlockPos standable(ServerLevel level, int x, int baseY, int z, int verticalRange, int height) {
        for (int i = 0; i <= verticalRange * 2; i++) {
            int dy = (i % 2 == 0) ? i / 2 : -(i + 1) / 2;
            BlockPos pos = new BlockPos(x, baseY + dy, z);
            if (canStand(level, pos, height)) {
                return pos;
            }
        }
        return null;
    }

    public static boolean canStand(ServerLevel level, BlockPos pos, int height) {
        if (pos.getY() <= level.getMinBuildHeight() || pos.getY() + height >= level.getMaxBuildHeight()) {
            return false;
        }
        if (!level.isLoaded(pos) || !level.isLoaded(pos.below())) {
            return false;
        }
        BlockPos below = pos.below();
        BlockState floor = level.getBlockState(below);
        if (!floor.isFaceSturdy(level, below, Direction.UP)) {
            return false;
        }
        for (int h = 0; h < height; h++) {
            BlockPos p = pos.above(h);
            if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return false;
            }
            if (!level.getFluidState(p).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * A standable spot around the player.
     *
     * @param minAngle angle range in degrees, 0 = in front of the player, 180 = behind
     * @param maxLight only accept spots darker than this (use 16 or more for "any light")
     */
    @Nullable
    public static Vec3 aroundPlayer(ServerPlayer player, double minAngle, double maxAngle,
                                    double minDist, double maxDist, int maxLight, int attempts) {
        ServerLevel level = player.serverLevel();
        RandomSource random = player.getRandom();
        boolean outdoors = level.canSeeSky(player.blockPosition());
        Vec3 fwd = Fx.forward(player);
        for (int a = 0; a < attempts; a++) {
            double angle = Math.toRadians(minAngle + random.nextDouble() * (maxAngle - minAngle));
            if (random.nextBoolean()) {
                angle = -angle;
            }
            Vec3 dir = Fx.rotateY(fwd, angle);
            double dist = minDist + random.nextDouble() * (maxDist - minDist);
            int x = Mth.floor(player.getX() + dir.x * dist);
            int z = Mth.floor(player.getZ() + dir.z * dist);
            BlockPos spot;
            if (outdoors && dist > 6.0D) {
                int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                spot = standable(level, x, surface, z, 3, 3);
            } else {
                spot = standable(level, x, Mth.floor(player.getY()), z, 5, 3);
            }
            if (spot == null) {
                continue;
            }
            if (maxLight <= 15 && level.getMaxLocalRawBrightness(spot) >= maxLight) {
                continue;
            }
            return new Vec3(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
        }
        return null;
    }

    /** First non-air block at or below pos (up to depth blocks), or pos.below() if none. */
    public static BlockPos groundBelow(ServerLevel level, BlockPos pos, int depth) {
        for (int i = 0; i <= depth; i++) {
            BlockPos q = pos.below(i);
            if (level.isLoaded(q) && !level.getBlockState(q).isAir()) {
                return q;
            }
        }
        return pos.below();
    }

    /** All blocks in a box around center whose state (and position) match. */
    public static List<BlockPos> findAll(ServerLevel level, BlockPos center, int radius, int radiusY,
                                         Predicate<BlockState> stateTest, @Nullable Predicate<BlockPos> posTest) {
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos q : BlockPos.betweenClosed(center.offset(-radius, -radiusY, -radius),
                center.offset(radius, radiusY, radius))) {
            if (!level.isLoaded(q)) {
                continue;
            }
            if (!stateTest.test(level.getBlockState(q))) {
                continue;
            }
            BlockPos immutable = q.immutable();
            if (posTest != null && !posTest.test(immutable)) {
                continue;
            }
            found.add(immutable);
        }
        return found;
    }

    private SpotFinder() {
    }
}
