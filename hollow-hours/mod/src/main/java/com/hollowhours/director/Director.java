package com.hollowhours.director;

import com.hollowhours.config.HollowConfig;
import com.hollowhours.entity.HollowEntity;
import com.hollowhours.fear.FearManager;
import com.hollowhours.fear.PlayerState;
import com.hollowhours.registry.ModSounds;
import com.hollowhours.util.Fx;
import com.hollowhours.util.Scheduler;
import com.hollowhours.util.SpotFinder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Decides when something happens to a player, and what. Pacing depends on fear (how scared the
 * player is right now) and dread (how long they have survived in this world).
 */
public final class Director {

    public enum Scare {
        FOOTSTEPS, WHISPER, BREATH, KNOCK, DOOR, TORCHES, CHEST, MINING, CAVE, FAKE_JOIN, FAKE_CHAT,
        DARKNESS, TURN_AROUND, HOLLOW;

        public String id() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    private static final String[] WHISPER_LINES = {
            "turn around",
            "i can see your light",
            "why are you still awake",
            "you left the door open",
            "don't look behind you",
            "it gets darker every night",
            "i like your house",
            "found you",
            "shhh",
            "you were not alone down there",
            "keep the torches lit",
            "are you sure you're alone?",
            "i was here first",
            "it's late, %s",
            "%s.",
    };

    private static final String[] FAKE_NAMES = {"Hollow", "nobody", "you", "TheOneWhoWatches", "null"};

    // ------------------------------------------------------------------ pacing

    public static void tickSecond(ServerPlayer player, PlayerState state, ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || FearManager.inGrace(player)) {
            return;
        }
        long now = level.getGameTime();
        if (state.nextEventTick == 0L) {
            state.nextEventTick = now + nextInterval(player, state);
        }
        if (now >= state.nextEventTick) {
            runRandom(player, state, level);
            state.nextEventTick = now + nextInterval(player, state);
        }
        maybeSummonHollow(player, state, level, now);
        if (state.fear >= 85.0F && player.getRandom().nextFloat() < 0.02F) {
            run(Scare.DARKNESS, player, state, false);
        }
    }

    private static long nextInterval(ServerPlayer player, PlayerState state) {
        double base = HollowConfig.eventIntervalSeconds() * 20.0D;
        double fearFactor = 1.4D - (state.fear / 100.0D) * 0.9D;
        double dreadFactor = 1.2D - FearManager.dread(player) * 0.4D;
        double intensity = Math.max(0.1D, HollowConfig.intensity());
        double ticks = base * fearFactor * dreadFactor / intensity;
        ticks *= 0.6D + player.getRandom().nextDouble() * 0.8D;
        return (long) Math.max(200.0D, ticks);
    }

    private static void runRandom(ServerPlayer player, PlayerState state, ServerLevel level) {
        List<Scare> pool = new ArrayList<>();
        List<Integer> weights = new ArrayList<>();
        float fear = state.fear;
        boolean indoors = !state.outdoors;
        add(pool, weights, Scare.FOOTSTEPS, fear >= 15.0F ? 10 : 4);
        add(pool, weights, Scare.WHISPER, fear >= 30.0F ? 8 : 0);
        add(pool, weights, Scare.BREATH, fear >= 45.0F ? 6 : 0);
        add(pool, weights, Scare.CAVE, state.underground || state.night ? 6 : 2);
        add(pool, weights, Scare.MINING, state.underground ? 6 : 0);
        add(pool, weights, Scare.KNOCK, indoors && (state.night || fear >= 40.0F) ? 8 : 0);
        add(pool, weights, Scare.DOOR, indoors ? 5 : 0);
        add(pool, weights, Scare.TORCHES, fear >= 25.0F ? 6 : 0);
        add(pool, weights, Scare.CHEST, indoors ? 4 : 0);
        add(pool, weights, Scare.FAKE_JOIN, fear >= 20.0F ? 3 : 0);
        add(pool, weights, Scare.FAKE_CHAT, fear >= 50.0F ? 4 : 0);
        add(pool, weights, Scare.TURN_AROUND, fear >= 60.0F && (state.night || state.underground) ? 4 : 0);
        add(pool, weights, Scare.DARKNESS, fear >= 70.0F ? 3 : 0);

        RandomSource random = player.getRandom();
        for (int attempt = 0; attempt < 4 && !pool.isEmpty(); attempt++) {
            int total = 0;
            for (int w : weights) {
                total += w;
            }
            int roll = random.nextInt(total);
            int index = 0;
            while (roll >= weights.get(index)) {
                roll -= weights.get(index);
                index++;
            }
            Scare scare = pool.get(index);
            if (run(scare, player, state, false)) {
                FearManager.addFear(player, 3.0F + random.nextFloat() * 5.0F);
                return;
            }
            pool.remove(index);
            weights.remove(index);
        }
    }

    private static void add(List<Scare> pool, List<Integer> weights, Scare scare, int weight) {
        if (weight > 0) {
            pool.add(scare);
            weights.add(weight);
        }
    }

    private static void maybeSummonHollow(ServerPlayer player, PlayerState state, ServerLevel level, long now) {
        if (!HollowConfig.hollowEnabled() || level.getDifficulty() == Difficulty.PEACEFUL || now < state.nextHollowTick) {
            return;
        }
        if (hollowActive(state, level)) {
            return;
        }
        if (!state.night && !state.underground) {
            return;
        }
        float chance = 0.004F + state.fear * 0.00025F;
        chance *= (float) HollowConfig.intensity() * (0.5F + FearManager.dread(player));
        if (state.light > 7) {
            chance *= 0.4F;
        }
        if (player.getRandom().nextFloat() >= chance) {
            return;
        }
        HollowEntity.Mode mode = HollowEntity.Mode.WATCH;
        if (FearManager.aggression(player, state) > 0.6F && player.getRandom().nextFloat() < 0.35F) {
            mode = HollowEntity.Mode.CREEP;
        }
        HollowEntity hollow = HollowEntity.spawnFor(player, mode, false);
        if (hollow != null) {
            state.activeHollow = hollow.getUUID();
            double jitter = 0.7D + player.getRandom().nextDouble() * 0.6D;
            state.nextHollowTick = now + (long) (HollowConfig.hollowCooldownSeconds() * 20.0D * jitter);
            if (player.getRandom().nextBoolean()) {
                Fx.playTo(player, ModSounds.HOLLOW_DRONE.get(), SoundSource.HOSTILE,
                        hollow.getX(), hollow.getEyeY(), hollow.getZ(), 1.6F, 1.0F);
            }
        } else {
            state.nextHollowTick = now + 200L;
        }
    }

    private static boolean hollowActive(PlayerState state, ServerLevel level) {
        if (state.activeHollow == null) {
            return false;
        }
        Entity entity = level.getEntity(state.activeHollow);
        if (entity != null && entity.isAlive()) {
            return true;
        }
        state.activeHollow = null;
        return false;
    }

    // ------------------------------------------------------------------ sleeping

    public static void tickSleeping(ServerPlayer player, PlayerState state) {
        if (!HollowConfig.bedScares() || !HollowConfig.hollowEnabled()) {
            return;
        }
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        long day = level.getDayTime() / 24000L;
        if (!state.sleepRolled) {
            state.sleepRolled = true;
            boolean eligible = day != state.lastBedScareDay && !FearManager.inGrace(player);
            float chance = (0.12F + state.fear / 250.0F + FearManager.dread(player) * 0.15F)
                    * (float) HollowConfig.intensity();
            state.bedScareArmed = eligible && player.getRandom().nextFloat() < chance;
            state.bedScareAtTick = 25 + player.getRandom().nextInt(50);
        }
        if (state.bedScareArmed && player.getSleepTimer() >= state.bedScareAtTick) {
            state.bedScareArmed = false;
            state.lastBedScareDay = day;
            bedScare(player, state);
        }
    }

    private static void bedScare(ServerPlayer player, PlayerState state) {
        player.stopSleepInBed(true, true);
        Scheduler.schedule(3, () -> {
            if (!Fx.valid(player)) {
                return;
            }
            Vec3 spot = SpotFinder.aroundPlayer(player, 0.0D, 180.0D, 2.0D, 3.5D, 99, 30);
            if (spot == null) {
                return;
            }
            HollowEntity hollow = HollowEntity.spawnAt(player, HollowEntity.Mode.FLASH, spot);
            if (hollow == null) {
                return;
            }
            state.activeHollow = hollow.getUUID();
            // Something turns your head.
            double dx = hollow.getX() - player.getX();
            double dz = hollow.getZ() - player.getZ();
            double dy = hollow.getEyeY() - player.getEyeY();
            float yaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
            float pitch = (float) (-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * (180.0D / Math.PI)));
            player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
            Fx.playTo(player, ModSounds.HOLLOW_DRONE.get(), SoundSource.HOSTILE,
                    hollow.getX(), hollow.getEyeY(), hollow.getZ(), 1.4F, 0.9F);
            FearManager.addFear(player, 20.0F);
            Scheduler.schedule(40, () -> {
                if (Fx.valid(player)) {
                    player.displayClientMessage(Component.translatable("block.minecraft.bed.not_safe"), true);
                }
            });
        });
    }

    // ------------------------------------------------------------------ the scares

    public static List<String> scareIds() {
        List<String> ids = new ArrayList<>();
        for (Scare scare : Scare.values()) {
            ids.add(scare.id());
        }
        return ids;
    }

    /**
     * Runs one scare. Returns false if it could not happen here (no door nearby, etc.).
     *
     * @param force skip config switches and conditions (commands and the self test)
     */
    public static boolean run(Scare scare, ServerPlayer player, PlayerState state, boolean force) {
        ServerLevel level = player.serverLevel();
        return switch (scare) {
            case FOOTSTEPS -> footsteps(player, level);
            case WHISPER -> nearEar(player, true);
            case BREATH -> nearEar(player, false);
            case KNOCK -> knock(player, level);
            case DOOR -> (force || (HollowConfig.openDoors() && griefing(level))) && door(player, level);
            case TORCHES -> (force || (HollowConfig.knockOutTorches() && griefing(level))) && torches(player, level);
            case CHEST -> chest(player, level);
            case MINING -> (force || state.underground) && mining(player, level);
            case CAVE -> cave(player);
            case FAKE_JOIN -> (force || HollowConfig.fakeChat()) && fakeJoin(player);
            case FAKE_CHAT -> (force || HollowConfig.fakeChat()) && fakeChat(player);
            case DARKNESS -> darkness(player);
            case TURN_AROUND -> (force || HollowConfig.hollowEnabled()) && turnAround(player, state, level);
            case HOLLOW -> summon(player, state, force);
        };
    }

    private static boolean griefing(ServerLevel level) {
        return level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private static boolean footsteps(ServerPlayer player, ServerLevel level) {
        RandomSource random = player.getRandom();
        Vec3 back = Fx.forward(player).scale(-1.0D);
        Vec3 side = Fx.rotateY(back, Math.PI / 2.0D).scale((random.nextDouble() - 0.5D) * 2.0D);
        Vec3 base = player.position();
        int steps = 4 + random.nextInt(4);
        double start = 2.0D + steps * 0.9D;
        int delay = 0;
        for (int i = 0; i < steps; i++) {
            double d = start - i * 0.9D;
            Vec3 at = base.add(back.scale(d)).add(side.scale(d / start));
            delay += 7 + random.nextInt(3);
            Scheduler.schedule(delay, () -> {
                if (!Fx.valid(player)) {
                    return;
                }
                BlockPos ground = SpotFinder.groundBelow(level, BlockPos.containing(at.x, at.y + 0.5D, at.z), 4);
                SoundType sound = level.getBlockState(ground).getSoundType();
                Fx.playTo(player, sound.getStepSound(), SoundSource.HOSTILE,
                        at.x, ground.getY() + 1.0D, at.z, sound.getVolume() * 0.45F, sound.getPitch() * 0.9F);
            });
        }
        return true;
    }

    private static boolean nearEar(ServerPlayer player, boolean whisper) {
        RandomSource random = player.getRandom();
        Vec3 at = Fx.around(player, 120.0D + random.nextDouble() * 120.0D, whisper ? 1.4D : 0.9D);
        Fx.playTo(player, whisper ? ModSounds.WHISPER.get() : ModSounds.BREATH.get(), SoundSource.HOSTILE, at,
                whisper ? 0.8F : 0.6F, 0.9F + random.nextFloat() * 0.2F);
        return true;
    }

    private static boolean knock(ServerPlayer player, ServerLevel level) {
        List<BlockPos> doors = SpotFinder.findAll(level, player.blockPosition(), 10, 4,
                state -> state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER,
                null);
        if (doors.isEmpty()) {
            return false;
        }
        BlockPos door = doors.get(player.getRandom().nextInt(doors.size()));
        level.playSound(null, door, ModSounds.KNOCK.get(), SoundSource.BLOCKS, 1.0F,
                0.95F + player.getRandom().nextFloat() * 0.1F);
        return true;
    }

    private static boolean door(ServerPlayer player, ServerLevel level) {
        List<BlockPos> doors = SpotFinder.findAll(level, player.blockPosition(), 10, 3,
                state -> state.getBlock() instanceof DoorBlock && state.is(BlockTags.WOODEN_DOORS)
                        && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && !state.getValue(DoorBlock.OPEN),
                pos -> !Fx.inView(player, Vec3.atCenterOf(pos), 0.6D));
        if (doors.isEmpty()) {
            return false;
        }
        BlockPos pos = doors.get(player.getRandom().nextInt(doors.size()));
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock door)) {
            return false;
        }
        door.setOpen(null, level, state, pos, true);
        if (player.getRandom().nextBoolean()) {
            Scheduler.schedule(60 + player.getRandom().nextInt(60), () -> {
                BlockState now = level.getBlockState(pos);
                if (now.getBlock() instanceof DoorBlock d && now.getValue(DoorBlock.OPEN)) {
                    d.setOpen(null, level, now, pos, false);
                }
            });
        }
        return true;
    }

    private static boolean isSmallLight(BlockState state) {
        return state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || state.is(Blocks.SOUL_TORCH)
                || state.is(Blocks.SOUL_WALL_TORCH) || state.is(Blocks.LANTERN) || state.is(Blocks.SOUL_LANTERN);
    }

    private static boolean torches(ServerPlayer player, ServerLevel level) {
        List<BlockPos> lights = SpotFinder.findAll(level, player.blockPosition(), 9, 4, Director::isSmallLight,
                pos -> !Fx.inView(player, Vec3.atCenterOf(pos), 0.35D));
        if (lights.isEmpty()) {
            return false;
        }
        Collections.shuffle(lights, new Random(player.getRandom().nextLong()));
        int count = 1 + player.getRandom().nextInt(Math.min(3, lights.size()));
        for (int i = 0; i < count; i++) {
            BlockPos pos = lights.get(i);
            Scheduler.schedule(1 + i * 12, () -> {
                if (isSmallLight(level.getBlockState(pos))) {
                    level.destroyBlock(pos, true);
                    level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
                }
            });
        }
        return true;
    }

    private static boolean chest(ServerPlayer player, ServerLevel level) {
        List<BlockPos> chests = SpotFinder.findAll(level, player.blockPosition(), 8, 3,
                state -> state.getBlock() instanceof ChestBlock, null);
        if (chests.isEmpty()) {
            return false;
        }
        BlockPos pos = chests.get(player.getRandom().nextInt(chests.size()));
        BlockState state = level.getBlockState(pos);
        level.blockEvent(pos, state.getBlock(), 1, 1);
        level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, 0.8F);
        Scheduler.schedule(25 + player.getRandom().nextInt(25), () -> {
            BlockState now = level.getBlockState(pos);
            if (now.getBlock() instanceof ChestBlock) {
                level.blockEvent(pos, now.getBlock(), 1, 0);
                level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, 0.8F);
            }
        });
        return true;
    }

    private static boolean mining(ServerPlayer player, ServerLevel level) {
        RandomSource random = player.getRandom();
        BlockPos found = null;
        for (int attempt = 0; attempt < 30 && found == null; attempt++) {
            Vec3 dir = Fx.rotateY(Fx.forward(player), random.nextDouble() * Math.PI * 2.0D);
            double dist = 9.0D + random.nextDouble() * 7.0D;
            BlockPos pos = BlockPos.containing(player.getX() + dir.x * dist, player.getY() + random.nextInt(7) - 3,
                    player.getZ() + dir.z * dist);
            if (level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.BASE_STONE_OVERWORLD)) {
                found = pos;
            }
        }
        if (found == null) {
            return false;
        }
        BlockPos pos = found;
        SoundType sound = level.getBlockState(pos).getSoundType();
        int hits = 3 + random.nextInt(3);
        for (int round = 0; round < 2; round++) {
            int offset = round * (hits * 6 + 30);
            for (int i = 0; i < hits; i++) {
                Scheduler.schedule(offset + i * 6, () -> {
                    if (Fx.valid(player)) {
                        Fx.playTo(player, sound.getHitSound(), SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.6F, 0.8F);
                    }
                });
            }
            Scheduler.schedule(offset + hits * 6, () -> {
                if (Fx.valid(player)) {
                    Fx.playTo(player, sound.getBreakSound(), SoundSource.BLOCKS, Vec3.atCenterOf(pos), 0.8F, 0.8F);
                }
            });
        }
        return true;
    }

    private static boolean cave(ServerPlayer player) {
        RandomSource random = player.getRandom();
        Vec3 at = Fx.around(player, random.nextDouble() * 360.0D, 8.0D + random.nextDouble() * 8.0D);
        Fx.playTo(player, SoundEvents.AMBIENT_CAVE, SoundSource.AMBIENT, at.x, at.y, at.z, 0.9F,
                0.6F + random.nextFloat() * 0.4F);
        return true;
    }

    private static boolean fakeJoin(ServerPlayer player) {
        String name = FAKE_NAMES[player.getRandom().nextInt(FAKE_NAMES.length)];
        player.sendSystemMessage(Component.translatable("multiplayer.player.joined", name).withStyle(ChatFormatting.YELLOW));
        Scheduler.schedule(20 * (8 + player.getRandom().nextInt(25)), () -> {
            if (Fx.valid(player)) {
                player.sendSystemMessage(Component.translatable("multiplayer.player.left", name).withStyle(ChatFormatting.YELLOW));
            }
        });
        return true;
    }

    private static boolean fakeChat(ServerPlayer player) {
        String line = WHISPER_LINES[player.getRandom().nextInt(WHISPER_LINES.length)];
        if (line.contains("%s")) {
            line = String.format(Locale.ROOT, line, player.getGameProfile().getName().toLowerCase(Locale.ROOT));
        }
        player.sendSystemMessage(Component.literal("<")
                .append(Component.literal("Hollow").withStyle(ChatFormatting.OBFUSCATED))
                .append("> " + line));
        return true;
    }

    private static boolean darkness(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80 + player.getRandom().nextInt(60), 0, false, false));
        nearEar(player, true);
        return true;
    }

    private static boolean turnAround(ServerPlayer player, PlayerState state, ServerLevel level) {
        if (hollowActive(state, level)) {
            return false;
        }
        HollowEntity hollow = HollowEntity.spawnFor(player, HollowEntity.Mode.FLASH, false);
        if (hollow == null) {
            return false;
        }
        state.activeHollow = hollow.getUUID();
        player.displayClientMessage(Component.literal("...turn around.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), true);
        Fx.playTo(player, ModSounds.BREATH.get(), SoundSource.HOSTILE, hollow.getX(), hollow.getEyeY(), hollow.getZ(), 0.7F, 0.9F);
        return true;
    }

    private static boolean summon(ServerPlayer player, PlayerState state, boolean force) {
        HollowEntity hollow = HollowEntity.spawnFor(player, HollowEntity.Mode.WATCH, force);
        if (hollow == null) {
            return false;
        }
        state.activeHollow = hollow.getUUID();
        return true;
    }

    private Director() {
    }
}
