package com.buildzero.playertwo.util;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Sound and geometry helpers. Sounds sent with {@code playTo} are heard by ONE player only,
 * which is what makes the fake footsteps and whispers work in multiplayer.
 */
public final class Fx {

    public static void playTo(ServerPlayer player, SoundEvent sound, SoundSource source,
                              double x, double y, double z, float volume, float pitch) {
        playTo(player, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, x, y, z, volume, pitch);
    }

    public static void playTo(ServerPlayer player, Holder<SoundEvent> sound, SoundSource source,
                              double x, double y, double z, float volume, float pitch) {
        player.connection.send(new ClientboundSoundPacket(sound, source, x, y, z, volume, pitch,
                player.getRandom().nextLong()));
    }

    public static void playTo(ServerPlayer player, SoundEvent sound, SoundSource source, Vec3 at,
                              float volume, float pitch) {
        playTo(player, sound, source, at.x, at.y, at.z, volume, pitch);
    }

    /** Horizontal unit vector the player is facing. */
    public static Vec3 forward(ServerPlayer player) {
        return Vec3.directionFromRotation(0.0F, player.getYRot());
    }

    /**
     * A point around the player at head height.
     *
     * @param angleDeg 0 = in front, 90 = to one side, 180 = behind
     */
    public static Vec3 around(ServerPlayer player, double angleDeg, double distance) {
        Vec3 dir = rotateY(forward(player), Math.toRadians(angleDeg));
        return new Vec3(player.getX() + dir.x * distance, player.getEyeY(), player.getZ() + dir.z * distance);
    }

    public static Vec3 rotateY(Vec3 v, double radians) {
        double c = Math.cos(radians);
        double s = Math.sin(radians);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }

    /** True if the point is inside the given cone of the player's view (dot of look vs direction). */
    public static boolean inView(ServerPlayer player, Vec3 point, double minDot) {
        Vec3 eye = player.getEyePosition();
        Vec3 to = point.subtract(eye);
        double len = to.length();
        if (len < 1.0E-4D) {
            return true;
        }
        return player.getViewVector(1.0F).dot(to.scale(1.0D / len)) > minDot;
    }

    /** True if no block blocks the view from the player's eyes to the point (glass does not block). */
    public static boolean clearSight(ServerPlayer player, Vec3 point) {
        Vec3 eye = player.getEyePosition();
        return player.level().clip(new ClipContext(eye, point, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    public static boolean canSee(ServerPlayer player, Vec3 point, double minDot) {
        return inView(player, point, minDot) && clearSight(player, point);
    }

    /** Still a valid target for delayed scares (not logged out, not dead, not respawned). */
    public static boolean valid(ServerPlayer player) {
        return player.isAlive() && !player.isRemoved() && !player.hasDisconnected();
    }

    private Fx() {
    }
}
