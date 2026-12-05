package com.buildzero.core;

import com.buildzero.core.util.Fx;
import com.buildzero.core.util.Scheduler;
import com.buildzero.core.util.SpotFinder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * There are no animals in Build 0, but something still hunts them. Every few minutes, somewhere
 * just out of sight, an animal dies: you might hear it, then find the meat and the experience.
 */
public final class Leftovers {
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private enum Kill {
        COW(Items.BEEF, Items.LEATHER, SoundEvents.COW_DEATH),
        PIG(Items.PORKCHOP, null, SoundEvents.PIG_DEATH),
        SHEEP(Items.MUTTON, Items.WHITE_WOOL, SoundEvents.SHEEP_DEATH),
        CHICKEN(Items.CHICKEN, Items.FEATHER, SoundEvents.CHICKEN_DEATH),
        RABBIT(Items.RABBIT, Items.RABBIT_HIDE, SoundEvents.RABBIT_DEATH);

        final Item meat;
        @Nullable
        final Item extra;
        final SoundEvent death;

        Kill(Item meat, @Nullable Item extra, SoundEvent death) {
            this.meat = meat;
            this.extra = extra;
            this.death = death;
        }
    }

    public static void tickSecond(ServerPlayer player) {
        if (!CoreConfig.leftovers() || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        long now = level.getGameTime();
        Long next = NEXT.get(player.getUUID());
        if (next == null) {
            NEXT.put(player.getUUID(), now + 20L * 75L);
            return;
        }
        if (now < next) {
            return;
        }
        boolean placed = spawn(player, false);
        NEXT.put(player.getUUID(), now + (placed ? interval(player.getRandom()) : 200L));
    }

    private static long interval(RandomSource random) {
        int min = CoreConfig.leftoverMinSeconds();
        int max = CoreConfig.leftoverMaxSeconds();
        return 20L * (min + random.nextInt(max - min + 1));
    }

    /** Places one kill near the player. Returns false if there was nowhere to put it. */
    public static boolean spawn(ServerPlayer player, boolean force) {
        ServerLevel level = player.serverLevel();
        RandomSource random = player.getRandom();
        Vec3 spot = null;
        for (int attempt = 0; attempt < 8 && spot == null; attempt++) {
            Vec3 candidate = SpotFinder.aroundPlayer(player, 45.0D, 180.0D, 12.0D, 28.0D, 99, 12);
            if (candidate != null && (force || !Fx.canSee(player, candidate.add(0.0D, 0.6D, 0.0D), 0.45D))) {
                spot = candidate;
            }
        }
        if (spot == null && force) {
            spot = SpotFinder.aroundPlayer(player, 0.0D, 180.0D, 3.0D, 8.0D, 99, 30);
        }
        if (spot == null) {
            return false;
        }
        Kill kill = Kill.values()[random.nextInt(Kill.values().length)];
        boolean fresh = force || random.nextFloat() < 0.45F;
        int log = CoreConfig.devLogs() ? DevLogs.nextUnfound(player) : -1;
        boolean withLog = log > 0 && (force || log == 1 || random.nextFloat() < 0.35F);
        final Vec3 at = spot;

        Runnable drop = () -> {
            int meat = 1 + random.nextInt(3);
            dropItem(level, at, new ItemStack(kill.meat, meat), random, false);
            if (kill.extra != null && random.nextBoolean()) {
                dropItem(level, at, new ItemStack(kill.extra, 1 + random.nextInt(2)), random, false);
            }
            if (withLog) {
                dropItem(level, at, DevLogs.book(log), random, true);
            }
            ExperienceOrb.award(level, at.add(0.0D, 0.3D, 0.0D), 1 + random.nextInt(3));
            level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5D, at.z, 20, 0.3D, 0.3D, 0.3D, 0.02D);
        };

        if (fresh) {
            // You hear it die. Then something eats.
            Fx.playTo(player, kill.death, SoundSource.NEUTRAL, at.x, at.y + 0.5D, at.z, 1.0F,
                    0.9F + random.nextFloat() * 0.2F);
            Scheduler.schedule(8, drop);
            for (int i = 0; i < 3; i++) {
                Scheduler.schedule(30 + i * 14, () -> {
                    if (Fx.valid(player)) {
                        Fx.playTo(player, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, at.x, at.y + 0.5D, at.z,
                                0.6F, 0.7F + random.nextFloat() * 0.2F);
                    }
                });
            }
        } else {
            drop.run();
        }
        return true;
    }

    private static void dropItem(ServerLevel level, Vec3 at, ItemStack stack, RandomSource random, boolean lasting) {
        ItemEntity item = new ItemEntity(level, at.x, at.y + 0.3D, at.z, stack);
        item.setDeltaMovement((random.nextDouble() - 0.5D) * 0.12D, 0.15D, (random.nextDouble() - 0.5D) * 0.12D);
        item.setDefaultPickUpDelay();
        if (lasting) {
            item.setExtendedLifetime();
        }
        level.addFreshEntity(item);
    }

    public static void forget(ServerPlayer player) {
        NEXT.remove(player.getUUID());
    }

    public static void clear() {
        NEXT.clear();
    }

    private Leftovers() {
    }
}
