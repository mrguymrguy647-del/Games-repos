package com.hollowhours.entity;

import com.hollowhours.config.HollowConfig;
import com.hollowhours.fear.FearManager;
import com.hollowhours.registry.ModEntities;
import com.hollowhours.registry.ModSounds;
import com.hollowhours.util.Fx;
import com.hollowhours.util.SpotFinder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * The Hollow. It stares. It only moves while you are not looking. Look at it too long and it
 * leaves... or it stops pretending. It hates bright light and cannot be killed by normal means.
 */
public class HollowEntity extends Monster {

    public enum Mode {
        /** Stands far away and stares. Vanishes when noticed. */
        WATCH,
        /** Gets closer every time you look away. */
        CREEP,
        /** Screams and runs at you. */
        CHASE,
        /** Appears right behind you for a moment. */
        FLASH
    }

    private static final EntityDataAccessor<Integer> DATA_MODE =
            SynchedEntityData.defineId(HollowEntity.class, EntityDataSerializers.INT);

    /** Dot product of look direction vs direction to the Hollow above which it counts as "looked at". */
    private static final double SEEN_DOT = 0.80D;
    private static final int MAX_AGE = 20 * 60 * 4;

    @Nullable
    private UUID targetId;
    private int age;
    private int modeTicks;
    private int seenTicks;
    private int unseenTicks;
    private int creepCooldown;
    private int attackCooldown;
    private int seenLimit = 20;
    private int chaseLimit = 200;
    private int flashLimit = 120;
    private int despawnIn = -1;

    public HollowEntity(EntityType<? extends HollowEntity> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.setMaxUpStep(1.0F);
        this.seenLimit = 12 + this.random.nextInt(24);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.3D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 80.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    // ------------------------------------------------------------------ spawning

    /**
     * Spawns a Hollow for a player. Returns null if no good spot was found.
     *
     * @param force ignore light requirements (used by commands and the self test)
     */
    @Nullable
    public static HollowEntity spawnFor(ServerPlayer target, Mode mode, boolean force) {
        ServerLevel level = target.serverLevel();
        int dark = force ? 99 : HollowConfig.safeLightLevel();
        Vec3 pos = switch (mode) {
            case WATCH -> SpotFinder.aroundPlayer(target, 60.0D, 180.0D, 20.0D, 34.0D, dark, 40);
            case CREEP -> SpotFinder.aroundPlayer(target, 90.0D, 180.0D, 12.0D, 20.0D, dark, 40);
            case CHASE -> SpotFinder.aroundPlayer(target, 100.0D, 180.0D, 9.0D, 14.0D, dark, 40);
            case FLASH -> SpotFinder.aroundPlayer(target, 150.0D, 180.0D, 2.5D, 4.0D, 99, 24);
        };
        if (pos == null && force) {
            pos = SpotFinder.aroundPlayer(target, 0.0D, 180.0D, 3.0D, 8.0D, 99, 60);
        }
        if (pos == null) {
            return null;
        }
        return spawnAt(target, mode, pos);
    }

    @Nullable
    public static HollowEntity spawnAt(ServerPlayer target, Mode mode, Vec3 pos) {
        ServerLevel level = target.serverLevel();
        HollowEntity hollow = ModEntities.HOLLOW.get().create(level);
        if (hollow == null) {
            return null;
        }
        hollow.moveTo(pos.x, pos.y, pos.z, target.getYRot() + 180.0F, 0.0F);
        hollow.targetId = target.getUUID();
        hollow.applyConfig();
        hollow.setMode(mode);
        hollow.faceInstantly(target);
        if (!level.addFreshEntity(hollow)) {
            return null;
        }
        if (mode == Mode.CHASE) {
            hollow.startChase(level, target);
        }
        return hollow;
    }

    private void applyConfig() {
        AttributeInstance damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) {
            damage.setBaseValue(HollowConfig.hollowDamage());
        }
    }

    // ------------------------------------------------------------------ synced data

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_MODE, Mode.WATCH.ordinal());
    }

    public Mode getMode() {
        int i = this.entityData.get(DATA_MODE);
        Mode[] modes = Mode.values();
        return i >= 0 && i < modes.length ? modes[i] : Mode.WATCH;
    }

    public void setMode(Mode mode) {
        this.entityData.set(DATA_MODE, mode.ordinal());
        this.modeTicks = 0;
        this.seenTicks = 0;
        this.unseenTicks = 0;
        if (mode == Mode.FLASH) {
            this.flashLimit = 80 + this.random.nextInt(60);
        }
    }

    public boolean isChasing() {
        return this.getMode() == Mode.CHASE;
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
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }

        ServerPlayer target = this.resolveTarget(level);
        if (target == null || level.getDifficulty() == Difficulty.PEACEFUL) {
            this.vanish(false);
            return;
        }

        if (this.despawnIn > 0) {
            this.faceInstantly(target);
            if (--this.despawnIn == 0) {
                this.vanish(false);
            }
            return;
        }

        double dist = this.distanceTo(target);
        if (dist > 96.0D || this.age > MAX_AGE) {
            this.vanish(false);
            return;
        }

        if (level.isDay() && level.canSeeSky(this.blockPosition()) && this.getMode() != Mode.FLASH) {
            this.vanish(true);
            return;
        }

        int safe = HollowConfig.safeLightLevel();
        boolean targetSafe = level.getMaxLocalRawBrightness(target.blockPosition()) >= safe;

        boolean seen = this.isSeenBy(target);
        if (seen) {
            this.seenTicks++;
            this.unseenTicks = 0;
            FearManager.addFear(target, 0.25F);
        } else {
            this.unseenTicks++;
            if (this.seenTicks > 0) {
                this.seenTicks--;
            }
        }

        switch (this.getMode()) {
            case WATCH -> this.tickWatch(level, target, dist, seen, targetSafe);
            case CREEP -> this.tickCreep(level, target, dist, seen, targetSafe);
            case CHASE -> this.tickChase(level, target, dist, targetSafe);
            case FLASH -> this.tickFlash(target, seen);
        }
    }

    private void tickWatch(ServerLevel level, ServerPlayer target, double dist, boolean seen, boolean targetSafe) {
        this.getNavigation().stop();
        this.faceInstantly(target);
        if (seen && this.seenTicks >= this.seenLimit) {
            float aggression = FearManager.aggression(target, FearManager.get(target));
            if (!targetSafe && dist < 40.0D && this.random.nextFloat() < 0.25F * aggression) {
                this.startChase(level, target);
            } else {
                this.vanish(true);
            }
            return;
        }
        if (this.modeTicks > 20 * 8 && this.unseenTicks > 60 && !targetSafe
                && FearManager.aggression(target, FearManager.get(target)) >= 0.3F) {
            this.setMode(Mode.CREEP);
            this.creepCooldown = 20;
            return;
        }
        if (this.modeTicks > 20 * 50) {
            this.vanish(false);
        }
    }

    private void tickCreep(ServerLevel level, ServerPlayer target, double dist, boolean seen, boolean targetSafe) {
        this.getNavigation().stop();
        this.faceInstantly(target);
        if (seen) {
            // Frozen while watched. Stare it down long enough and it gives up... or snaps.
            if (this.seenTicks >= this.seenLimit + 30) {
                if (dist < 10.0D && !targetSafe && this.random.nextFloat() < 0.5F) {
                    this.startChase(level, target);
                } else {
                    this.vanish(true);
                }
            }
            return;
        }
        if (this.creepCooldown > 0) {
            this.creepCooldown--;
            return;
        }
        if (dist <= 6.5D && !targetSafe) {
            this.startChase(level, target);
            return;
        }
        double keepAway = targetSafe ? 14.0D : 3.0D;
        double step = Math.min(dist - keepAway, 2.5D + this.random.nextDouble() * 3.0D);
        if (step > 0.75D) {
            this.creepToward(level, target, step);
        } else if (targetSafe && this.modeTicks > 20 * 30) {
            this.vanish(false);
            return;
        }
        this.creepCooldown = 25 + this.random.nextInt(45);
        if (this.modeTicks > 20 * 120) {
            this.vanish(false);
        }
    }

    private boolean creepToward(ServerLevel level, ServerPlayer target, double step) {
        Vec3 to = target.position().subtract(this.position());
        Vec3 flat = new Vec3(to.x, 0.0D, to.z);
        if (flat.lengthSqr() < 1.0E-4D) {
            return false;
        }
        Vec3 dir = flat.normalize();
        int safe = HollowConfig.safeLightLevel();
        for (int attempt = 0; attempt < 8; attempt++) {
            Vec3 d = Fx.rotateY(dir, (this.random.nextDouble() - 0.5D) * 1.2D);
            double len = step * (0.7D + this.random.nextDouble() * 0.3D);
            int x = Mth.floor(this.getX() + d.x * len);
            int z = Mth.floor(this.getZ() + d.z * len);
            BlockPos spot = SpotFinder.standable(level, x, Mth.floor(this.getY()), z, 4, 3);
            if (spot == null || level.getMaxLocalRawBrightness(spot) >= safe) {
                continue;
            }
            Vec3 feet = new Vec3(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
            if (Fx.canSee(target, feet.add(0.0D, 2.0D, 0.0D), 0.55D)) {
                continue;
            }
            this.teleportTo(feet.x, feet.y, feet.z);
            return true;
        }
        return false;
    }

    private void startChase(ServerLevel level, ServerPlayer target) {
        this.setMode(Mode.CHASE);
        this.chaseLimit = 20 * (6 + this.random.nextInt(6));
        this.setAggressive(true);
        level.playSound(null, this.getX(), this.getEyeY(), this.getZ(), ModSounds.HOLLOW_SCREAM.get(),
                SoundSource.HOSTILE, 2.5F, 0.9F + this.random.nextFloat() * 0.2F);
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        FearManager.addFear(target, 25.0F);
    }

    private void tickChase(ServerLevel level, ServerPlayer target, double dist, boolean targetSafe) {
        if (targetSafe && this.modeTicks > 10) {
            // It will not follow you into the light.
            this.vanish(true);
            return;
        }
        if (this.modeTicks > this.chaseLimit) {
            this.vanish(true);
            return;
        }
        double speed = 1.1D * Mth.clamp(HollowConfig.intensity(), 0.8D, 1.15D);
        this.getNavigation().moveTo(target, speed);
        this.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (dist < 2.3D && this.attackCooldown <= 0 && this.hasLineOfSight(target)) {
            this.attackCooldown = 20;
            if (this.doHurtTarget(target)) {
                target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
                Fx.playTo(target, ModSounds.STINGER.get(), SoundSource.HOSTILE,
                        this.getX(), this.getEyeY(), this.getZ(), 1.0F, 1.0F);
                FearManager.addFear(target, 15.0F);
                if (this.random.nextFloat() < 0.6F) {
                    this.vanish(true);
                }
            }
        }
    }

    private void tickFlash(ServerPlayer target, boolean seen) {
        this.getNavigation().stop();
        this.faceInstantly(target);
        if (seen && this.seenTicks >= 2) {
            Fx.playTo(target, ModSounds.STINGER.get(), SoundSource.HOSTILE,
                    this.getX(), this.getEyeY(), this.getZ(), 1.0F, 0.9F + this.random.nextFloat() * 0.2F);
            target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
            FearManager.addFear(target, 20.0F);
            this.despawnIn = 5 + this.random.nextInt(5);
            return;
        }
        if (this.modeTicks > this.flashLimit) {
            Fx.playTo(target, ModSounds.BREATH.get(), SoundSource.HOSTILE,
                    this.getX(), this.getEyeY(), this.getZ(), 0.7F, 0.9F);
            this.vanish(false);
        }
    }

    /** Leaves in a puff of smoke. */
    public void vanish(boolean withSound) {
        if (this.isRemoved()) {
            return;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + this.getBbHeight() * 0.5D,
                    this.getZ(), 25, 0.25D, this.getBbHeight() * 0.3D, 0.25D, 0.01D);
            if (withSound) {
                serverLevel.playSound(null, this.getX(), this.getEyeY(), this.getZ(), ModSounds.HOLLOW_VANISH.get(),
                        SoundSource.HOSTILE, 1.2F, 0.8F + this.random.nextFloat() * 0.3F);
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
        if (!this.level().isClientSide && source.getEntity() instanceof Player) {
            this.vanish(true);
        }
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return true;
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

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (this.isChasing()) {
            super.playStepSound(pos, state);
        }
    }
}
