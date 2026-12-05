package com.hollowhours.fear;

import com.hollowhours.config.HollowConfig;
import com.hollowhours.director.Director;
import com.hollowhours.registry.ModSounds;
import com.hollowhours.util.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Fear rises in the dark, at night, underground and when you are alone.
 * It falls in bright light, in daylight and near friends. Everything else reads it.
 */
public final class FearManager {
    private static final String NBT_FEAR = "hollowhours_fear";
    private static final Map<UUID, PlayerState> STATES = new HashMap<>();

    public static PlayerState get(ServerPlayer player) {
        return STATES.computeIfAbsent(player.getUUID(), id -> {
            PlayerState state = new PlayerState(Math.floorMod(id.hashCode(), 20));
            state.fear = Mth.clamp(player.getPersistentData().getFloat(NBT_FEAR), 0.0F, 100.0F);
            return state;
        });
    }

    public static void forget(ServerPlayer player) {
        PlayerState state = STATES.remove(player.getUUID());
        if (state != null) {
            player.getPersistentData().putFloat(NBT_FEAR, state.fear);
        }
    }

    public static void clear() {
        STATES.clear();
    }

    public static void addFear(ServerPlayer player, float amount) {
        setFear(player, get(player).fear + amount * (float) Math.max(0.25D, HollowConfig.intensity()));
    }

    public static void setFear(ServerPlayer player, float value) {
        PlayerState state = get(player);
        state.fear = Mth.clamp(value, 0.0F, 100.0F);
        player.getPersistentData().putFloat(NBT_FEAR, state.fear);
    }

    /** Ticks this player has played in this world. */
    public static int playTicks(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
    }

    /** Slowly grows from 0 to 1 over the first 90 minutes of play: the world gets worse. */
    public static float dread(ServerPlayer player) {
        return Mth.clamp(playTicks(player) / (20.0F * 60.0F * 90.0F), 0.0F, 1.0F);
    }

    public static boolean inGrace(ServerPlayer player) {
        return playTicks(player) < HollowConfig.graceMinutes() * 1200;
    }

    /** 0..1, how bold The Hollow is allowed to be with this player. */
    public static float aggression(ServerPlayer player, PlayerState state) {
        float base = 0.55F * (state.fear / 100.0F) + 0.45F * dread(player);
        return Mth.clamp(base * (float) HollowConfig.intensity(), 0.0F, 1.0F);
    }

    public static boolean affects(ServerPlayer player) {
        if (player.isSpectator()) {
            return false;
        }
        return !player.isCreative() || HollowConfig.affectCreative();
    }

    /** Called every server tick for every player. */
    public static void tickPlayer(ServerPlayer player) {
        if (!affects(player) || HollowConfig.intensity() <= 0.0D) {
            return;
        }
        ServerLevel level = player.serverLevel();
        PlayerState state = get(player);

        if (player.isSleeping()) {
            Director.tickSleeping(player, state);
        } else {
            state.sleepRolled = false;
            state.bedScareArmed = false;
        }

        if ((player.tickCount + state.phase) % 20 == 0) {
            updateFear(player, state, level);
            Director.tickSecond(player, state, level);
        }

        if (HollowConfig.heartbeat() && state.fear >= 60.0F) {
            if (--state.heartbeatCooldown <= 0) {
                float f = (state.fear - 60.0F) / 40.0F;
                Fx.playTo(player, ModSounds.HEARTBEAT.get(), SoundSource.PLAYERS,
                        player.getX(), player.getEyeY(), player.getZ(), 0.35F + 0.45F * f, 1.0F + 0.12F * f);
                state.heartbeatCooldown = (int) Mth.lerp(f, 32.0F, 17.0F);
            }
        }
    }

    private static void updateFear(ServerPlayer player, PlayerState state, ServerLevel level) {
        BlockPos feet = player.blockPosition();
        int light = Math.max(level.getMaxLocalRawBrightness(feet),
                level.getMaxLocalRawBrightness(BlockPos.containing(player.getEyePosition())));
        boolean overworld = level.dimension() == Level.OVERWORLD;
        boolean sky = level.canSeeSky(feet);
        boolean night = overworld && level.isNight();
        boolean underground = !sky && player.getY() < level.getSeaLevel() - 6;

        boolean alone = true;
        for (ServerPlayer other : level.players()) {
            if (other != player && !other.isSpectator() && other.distanceToSqr(player) < 24.0D * 24.0D) {
                alone = false;
                break;
            }
        }

        state.light = light;
        state.night = night;
        state.outdoors = sky;
        state.underground = underground;
        state.alone = alone;

        if (!overworld) {
            state.fear = Math.max(0.0F, state.fear - 0.5F);
            return;
        }

        float delta;
        if (light <= 3) {
            delta = 1.4F;
        } else if (light <= 7) {
            delta = 0.5F;
        } else if (light >= 12) {
            delta = -1.6F;
        } else {
            delta = -0.4F;
        }
        if (sky && !night) {
            delta -= 2.5F;
        }
        if (sky && night) {
            delta += 0.3F;
        }
        if (underground) {
            delta += 0.3F;
        }
        if (!alone) {
            delta -= 0.6F;
        } else if (delta > 0.0F) {
            delta *= 1.25F;
        }
        if (delta > 0.0F) {
            delta *= (float) HollowConfig.intensity() * (0.6F + 0.8F * dread(player));
        }
        state.fear = Mth.clamp(state.fear + delta, 0.0F, 100.0F);
        player.getPersistentData().putFloat(NBT_FEAR, state.fear);
    }

    private FearManager() {
    }
}
