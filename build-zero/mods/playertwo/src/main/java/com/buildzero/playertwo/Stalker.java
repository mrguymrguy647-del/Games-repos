package com.buildzero.playertwo;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Decides when Player Two shows up for each player. */
public final class Stalker {
    private static final Map<UUID, State> STATES = new HashMap<>();

    private static final class State {
        long nextTick;
        UUID active;
    }

    public static void tickSecond(ServerPlayer player) {
        if (!PTConfig.enabled() || player.isSpectator() || (player.isCreative() && !PTConfig.affectCreative())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        int played = player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
        if (played < PTConfig.graceMinutes() * 1200) {
            return;
        }
        State state = STATES.computeIfAbsent(player.getUUID(), id -> new State());
        long now = level.getGameTime();
        if (now < state.nextTick) {
            return;
        }
        if (state.active != null) {
            Entity entity = level.getEntity(state.active);
            if (entity != null && entity.isAlive()) {
                return;
            }
            state.active = null;
            state.nextTick = now + PTConfig.cooldownSeconds() * 20L;
            return;
        }
        double perSecond = PTConfig.appearancesPerHour() / 3600.0D;
        if (level.isNight()) {
            perSecond *= 1.5D;
        }
        if (player.getRandom().nextDouble() >= perSecond) {
            return;
        }
        float roll = player.getRandom().nextFloat();
        PlayerTwoEntity.Mode mode = roll < 0.55F ? PlayerTwoEntity.Mode.WATCH
                : roll < 0.88F ? PlayerTwoEntity.Mode.STALK : PlayerTwoEntity.Mode.BEHIND;
        PlayerTwoEntity two = PlayerTwoEntity.spawnFor(player, mode, false);
        if (two != null) {
            state.active = two.getUUID();
        } else {
            state.nextTick = now + 200L;
        }
    }

    public static void forget(ServerPlayer player) {
        STATES.remove(player.getUUID());
    }

    public static void clear() {
        STATES.clear();
    }

    private Stalker() {
    }
}
