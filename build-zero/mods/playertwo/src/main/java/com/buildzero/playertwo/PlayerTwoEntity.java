package com.buildzero.playertwo;

import com.buildzero.playertwo.util.Fx;
import com.buildzero.playertwo.util.SpotFinder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Player Two. It wears the skin of whoever is looking at it, and a black bar where its face should be.
 * It copies you. It watches you. If you look at it for too long, you see its real face for a split second.
 */
public class PlayerTwoEntity extends PathfinderMob {

    public enum Mode {
        /** Far away, standing still, copying what you do. */
        WATCH,
        /** Walks closer while you are not looking; freezes when you are. */
        STALK,
        /** Right behind you, waiting for you to turn around. */
        BEHIND
    }

    public static final int FACE_COUNT = 8;
    private static final int REVEAL_TICKS = 9;
    private static final double SEEN_DOT = 0.82D;
    /** It only shows its face up close. */
    private static final double ENCOUNTER_RANGE = 8.0D;

    private static final EntityDataAccessor<Boolean> DATA_REVEALED =
            SynchedEntityData.defineId(PlayerTwoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FACE =
            SynchedEntityData.defineId(PlayerTwoEntity.class, EntityDataSerializers.INT);

    @Nullable
    private UUID targetId;
    private Mode mode = Mode.WATCH;
    private int age;
    private int modeTicks;
    private int seenTicks;
    private int unseenTicks;
    private boolean spotted;
    private boolean announced;
    private int vanishIn = -1;
    /** CI screenshots only: stand still and do nothing until revealed by hand. */
    private boolean posing;

    public PlayerTwoEntity(EntityType<? extends PlayerTwoEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.FOLLOW_RANGE, 96.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    // ------------------------------------------------------------------ spawning

    @Nullable
    public static PlayerTwoEntity spawnFor(ServerPlayer target, Mode mode, boolean force) {
        Vec3 pos = switch (mode) {
            case WATCH -> SpotFinder.aroundPlayer(target, 0.0D, 180.0D, 24.0D, 40.0D, 99, 40);
            case STALK -> SpotFinder.aroundPlayer(target, 110.0D, 180.0D, 14.0D, 22.0D, 99, 40);
            case BEHIND -> SpotFinder.aroundPlayer(target, 160.0D, 180.0D, 2.5D, 3.5D, 99, 30);
        };
        if (pos == null && force) {
            pos = SpotFinder.aroundPlayer(target, 0.0D, 180.0D, 3.0D, 10.0D, 99, 60);
        }
        if (pos == null) {
            return null;
        }
        return spawnAt(target, mode, pos);
    }

    @Nullable
    public static PlayerTwoEntity spawnAt(ServerPlayer target, Mode mode, Vec3 pos) {
        ServerLevel level = target.serverLevel();
        PlayerTwoEntity two = PTRegistry.PLAYER_TWO.get().create(level);
        if (two == null) {
            return null;
        }
        two.moveTo(pos.x, pos.y, pos.z, target.getYRot(), 0.0F);
        two.targetId = target.getUUID();
        two.mode = mode;
        two.setCustomName(Component.literal(target.getGameProfile().getName()));
        two.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(level.random.nextBoolean() ? Items.IRON_SWORD : Items.STONE_PICKAXE));
        two.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        two.faceInstantly(target);
        if (!level.addFreshEntity(two)) {
            return null;
        }
        if (PTConfig.fakeJoin() && mode != Mode.BEHIND && level.random.nextFloat() < 0.6F) {
            target.sendSystemMessage(Component.translatable("multiplayer.player.joined",
                    target.getGameProfile().getName()).withStyle(ChatFormatting.YELLOW));
            two.announced = true;
        }
        return two;
    }

    // ------------------------------------------------------------------ synced state

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_REVEALED, false);
        this.entityData.define(DATA_FACE, 0);
    }

    public boolean isRevealed() {
        return this.entityData.get(DATA_REVEALED);
    }

    public int getFace() {
        return Math.floorMod(this.entityData.get(DATA_FACE), FACE_COUNT);
    }

    public Mode getMode() {
        return this.mode;
    }

    /** For the CI screenshots: freeze in place, ignore the player, wait to be revealed. */
    public void setPosing(boolean posing) {
        this.posing = posing;
    }

    // ------------------------------------------------------------------ behaviour

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel serverLevel && !this.isRemoved()) {
            this.serverTick(serverLevel);
        }
    }

    private void serverTick(ServerLevel level) {
        this.age++;
        this.modeTicks++;
        ServerPlayer target = this.resolveTarget(level);
        if (target == null) {
            this.vanish(false);
            return;
        }
        if (this.posing) {
            this.getNavigation().stop();
            this.faceInstantly(target);
            if (this.vanishIn > 0 && --this.vanishIn == 0) {
                this.vanish(true);
            }
            return;
        }
        if (this.vanishIn > 0) {
            this.getNavigation().stop();
            this.faceInstantly(target);
            if (--this.vanishIn == 0) {
                this.vanish(true);
            }
            return;
        }
        double dist = this.distanceTo(target);
        if (dist > 128.0D || this.age > 20 * 60 * 5) {
            this.vanish(false);
            return;
        }

        boolean seen = this.isSeenBy(target);
        if (seen) {
            this.seenTicks++;
            this.unseenTicks = 0;
        } else {
            this.unseenTicks++;
            this.seenTicks = 0;
        }
        this.mimic(target);

        switch (this.mode) {
            case WATCH -> this.tickWatch(target, dist, seen);
            case STALK -> this.tickStalk(target, dist, seen);
            case BEHIND -> this.tickBehind(target, seen);
        }
    }

    /** Crouches when you crouch, jumps when you jump. */
    private void mimic(ServerPlayer target) {
        Pose wanted = target.isShiftKeyDown() ? Pose.CROUCHING : Pose.STANDING;
        if (this.getPose() != wanted) {
            this.setPose(wanted);
        }
        if (this.onGround() && !target.onGround() && target.getDeltaMovement().y > 0.2D) {
            this.jumpFromGround();
        }
    }

    private void tickWatch(ServerPlayer target, double dist, boolean seen) {
        this.getNavigation().stop();
        this.faceInstantly(target);
        if (seen) {
            this.spotted = true;
            if (this.seenTicks >= 6 && dist <= ENCOUNTER_RANGE) {
                this.encounter(target);
            }
            return;
        }
        if (this.spotted && this.unseenTicks > 6) {
            // You saw it. You looked away. Now it is either gone... or coming.
            if (this.random.nextBoolean()) {
                this.vanish(false);
            } else {
                this.mode = Mode.STALK;
                this.modeTicks = 0;
                this.spotted = false;
            }
            return;
        }
        if (this.unseenTicks > 20 * 12 && this.random.nextFloat() < 0.01F) {
            this.mode = Mode.STALK;
            this.modeTicks = 0;
            return;
        }
        if (this.modeTicks > 20 * 90) {
            this.vanish(false);
        }
    }

    private void tickStalk(ServerPlayer target, double dist, boolean seen) {
        if (seen) {
            // Frozen while you look at it. Close enough, and it stops pretending.
            this.getNavigation().stop();
            this.faceInstantly(target);
            if (this.seenTicks >= 5 && dist <= ENCOUNTER_RANGE) {
                this.encounter(target);
            } else if (this.seenTicks > 20 * 10) {
                this.vanish(false);
            }
            return;
        }
        if (dist <= 3.0D) {
            this.getNavigation().stop();
            this.mode = Mode.BEHIND;
            this.modeTicks = 0;
            return;
        }
        if (this.modeTicks % 10 == 0) {
            this.getNavigation().moveTo(target, 1.15D);
        }
        if (this.modeTicks > 20 * 120) {
            this.vanish(false);
        }
    }

    private void tickBehind(ServerPlayer target, boolean seen) {
        this.getNavigation().stop();
        this.faceInstantly(target);
        if (seen) {
            this.encounter(target);
            return;
        }
        if (this.modeTicks == 60) {
            Fx.playTo(target, PTRegistry.BREATH.get(), SoundSource.HOSTILE, this.getX(), this.getEyeY(), this.getZ(), 0.7F, 1.0F);
        }
        if (this.modeTicks > 20 * 20) {
            this.vanish(false);
        }
    }

    /** The split second where you see what is under the bar. */
    public void encounter(ServerPlayer target) {
        this.encounter(target, REVEAL_TICKS);
    }

    /** @param holdTicks how long the face stays (the self test holds it longer so a screenshot can catch it) */
    public void encounter(ServerPlayer target, int holdTicks) {
        if (this.vanishIn > 0 || this.isRevealed()) {
            return;
        }
        this.entityData.set(DATA_FACE, this.random.nextInt(FACE_COUNT));
        this.entityData.set(DATA_REVEALED, true);
        this.vanishIn = Math.max(1, holdTicks);
        this.faceInstantly(target);
        Vec3 lunge = target.position().subtract(this.position());
        double gap = lunge.horizontalDistance() - 1.8D;
        if (!this.posing && gap > 0.4D) {
            // A short lunge towards you. Ground friction stops it after roughly 2.2x the push.
            double push = Math.min(gap, 1.2D) * 0.454D;
            Vec3 dir = new Vec3(lunge.x, 0.0D, lunge.z).normalize();
            this.setDeltaMovement(dir.x * push, 0.1D, dir.z * push);
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.getX(), this.getEyeY(), this.getZ(), PTRegistry.REVEAL.get(),
                    SoundSource.HOSTILE, 1.6F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        Fx.playTo(target, PTRegistry.STATIC.get(), SoundSource.HOSTILE, target.getX(), target.getEyeY(), target.getZ(), 0.9F, 1.0F);
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false));
    }

    public void vanish(boolean withEffects) {
        if (this.isRemoved()) {
            return;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0D, this.getZ(),
                    withEffects ? 30 : 8, 0.25D, 0.6D, 0.25D, 0.01D);
            if (this.announced && this.targetId != null) {
                Player player = serverLevel.getPlayerByUUID(this.targetId);
                if (player instanceof ServerPlayer target) {
                    target.sendSystemMessage(Component.translatable("multiplayer.player.left",
                            target.getGameProfile().getName()).withStyle(ChatFormatting.YELLOW));
                }
            }
        }
        this.discard();
    }

    // ------------------------------------------------------------------ helpers

    @Nullable
    private ServerPlayer resolveTarget(ServerLevel level) {
        if (this.targetId != null) {
            Player player = level.getPlayerByUUID(this.targetId);
            if (player instanceof ServerPlayer serverPlayer && serverPlayer.isAlive() && !serverPlayer.isSpectator()) {
                return serverPlayer;
            }
            return null;
        }
        Player nearest = level.getNearestPlayer(this, 64.0D);
        if (nearest instanceof ServerPlayer serverPlayer && !serverPlayer.isSpectator()) {
            this.targetId = serverPlayer.getUUID();
            this.setCustomName(Component.literal(serverPlayer.getGameProfile().getName()));
            return serverPlayer;
        }
        return null;
    }

    public boolean isSeenBy(ServerPlayer player) {
        Vec3 head = new Vec3(this.getX(), this.getEyeY(), this.getZ());
        Vec3 chest = new Vec3(this.getX(), this.getY() + this.getBbHeight() * 0.5D, this.getZ());
        return Fx.canSee(player, head, SEEN_DOT) || Fx.canSee(player, chest, SEEN_DOT);
    }

    private void faceInstantly(Entity entity) {
        double dx = entity.getX() - this.getX();
        double dz = entity.getZ() - this.getZ();
        double dy = entity.getEyeY() - this.getEyeY();
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI)));
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.yHeadRot = yaw;
        this.setXRot(pitch);
    }

    // ------------------------------------------------------------------ vanilla overrides

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!this.level().isClientSide && source.getEntity() instanceof ServerPlayer player) {
            this.encounter(player);
        }
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }
}
