package com.hollowhours.config;

import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Settings live in config/hollowhours-common.toml. Every getter falls back to the
 * default if the config has not been loaded yet, so a missing file never crashes the game.
 */
public final class HollowConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.DoubleValue INTENSITY;
    private static final ForgeConfigSpec.IntValue EVENT_INTERVAL_SECONDS;
    private static final ForgeConfigSpec.IntValue GRACE_MINUTES;
    private static final ForgeConfigSpec.BooleanValue AFFECT_CREATIVE;

    private static final ForgeConfigSpec.BooleanValue HOLLOW_ENABLED;
    private static final ForgeConfigSpec.IntValue HOLLOW_COOLDOWN_SECONDS;
    private static final ForgeConfigSpec.IntValue SAFE_LIGHT_LEVEL;
    private static final ForgeConfigSpec.DoubleValue HOLLOW_DAMAGE;

    private static final ForgeConfigSpec.BooleanValue KNOCK_OUT_TORCHES;
    private static final ForgeConfigSpec.BooleanValue OPEN_DOORS;
    private static final ForgeConfigSpec.BooleanValue FAKE_CHAT;
    private static final ForgeConfigSpec.BooleanValue BED_SCARES;
    private static final ForgeConfigSpec.BooleanValue HEARTBEAT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.comment("General pacing of the horror.").push("general");
        INTENSITY = b.comment("Overall scare intensity. 0.5 = calmer, 1.0 = default, 2.0 = brutal. 0 turns scares off.")
                .defineInRange("intensity", 1.0D, 0.0D, 3.0D);
        EVENT_INTERVAL_SECONDS = b.comment("Average seconds between scare events at medium fear (fear makes them more frequent).")
                .defineInRange("eventIntervalSeconds", 75, 15, 1800);
        GRACE_MINUTES = b.comment("Minutes of play in a world before anything starts happening.")
                .defineInRange("graceMinutes", 5, 0, 600);
        AFFECT_CREATIVE = b.comment("If true, creative-mode players also get scare events.")
                .define("affectCreative", false);
        b.pop();

        b.comment("The Hollow: a tall figure that watches from the dark and only moves when you are not looking.").push("hollow");
        HOLLOW_ENABLED = b.comment("Whether The Hollow can appear on its own.")
                .define("enabled", true);
        HOLLOW_COOLDOWN_SECONDS = b.comment("Minimum average seconds between appearances for one player.")
                .defineInRange("cooldownSeconds", 240, 30, 7200);
        SAFE_LIGHT_LEVEL = b.comment("The Hollow will not come close to a player standing in this light level or brighter. Torches give 14.")
                .defineInRange("safeLightLevel", 9, 1, 16);
        HOLLOW_DAMAGE = b.comment("Damage of one hit (2 = one heart).")
                .defineInRange("damage", 6.0D, 0.0D, 40.0D);
        b.pop();

        b.comment("Individual scare events.").push("events");
        KNOCK_OUT_TORCHES = b.comment("Something knocks torches off walls when you are not looking (they drop as items). Respects mobGriefing.")
                .define("knockOutTorches", true);
        OPEN_DOORS = b.comment("Wooden doors creak open by themselves. Respects mobGriefing.")
                .define("openDoors", true);
        FAKE_CHAT = b.comment("Fake chat lines and fake 'joined the game' messages (only you see them).")
                .define("fakeChat", true);
        BED_SCARES = b.comment("Sometimes you get woken up. You are not alone.")
                .define("bedScares", true);
        HEARTBEAT = b.comment("Hear your heartbeat when fear is high.")
                .define("heartbeat", true);
        b.pop();

        SPEC = b.build();
    }

    public static double intensity() {
        return get(INTENSITY, 1.0D);
    }

    public static int eventIntervalSeconds() {
        return get(EVENT_INTERVAL_SECONDS, 75);
    }

    public static int graceMinutes() {
        return get(GRACE_MINUTES, 5);
    }

    public static boolean affectCreative() {
        return get(AFFECT_CREATIVE, false);
    }

    public static boolean hollowEnabled() {
        return get(HOLLOW_ENABLED, true);
    }

    public static int hollowCooldownSeconds() {
        return get(HOLLOW_COOLDOWN_SECONDS, 240);
    }

    public static int safeLightLevel() {
        return get(SAFE_LIGHT_LEVEL, 9);
    }

    public static double hollowDamage() {
        return get(HOLLOW_DAMAGE, 6.0D);
    }

    public static boolean knockOutTorches() {
        return get(KNOCK_OUT_TORCHES, true);
    }

    public static boolean openDoors() {
        return get(OPEN_DOORS, true);
    }

    public static boolean fakeChat() {
        return get(FAKE_CHAT, true);
    }

    public static boolean bedScares() {
        return get(BED_SCARES, true);
    }

    public static boolean heartbeat() {
        return get(HEARTBEAT, true);
    }

    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoadedYet) {
            return fallback;
        }
    }

    private HollowConfig() {
    }
}
