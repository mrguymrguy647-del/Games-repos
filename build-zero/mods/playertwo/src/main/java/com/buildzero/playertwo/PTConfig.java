package com.buildzero.playertwo;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/playertwo-common.toml */
public final class PTConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.BooleanValue ENABLED;
    private static final ForgeConfigSpec.IntValue GRACE_MINUTES;
    private static final ForgeConfigSpec.IntValue COOLDOWN_SECONDS;
    private static final ForgeConfigSpec.DoubleValue APPEARANCES_PER_HOUR;
    private static final ForgeConfigSpec.BooleanValue FAKE_JOIN;
    private static final ForgeConfigSpec.BooleanValue SCREEN_FLASH;
    private static final ForgeConfigSpec.BooleanValue AFFECT_CREATIVE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("playertwo");
        ENABLED = b.comment("Whether Player Two shows up on its own.").define("enabled", true);
        GRACE_MINUTES = b.comment("Minutes of play in a world before it can show up.").defineInRange("graceMinutes", 3, 0, 600);
        COOLDOWN_SECONDS = b.comment("Minimum seconds between two appearances for one player.").defineInRange("cooldownSeconds", 150, 20, 7200);
        APPEARANCES_PER_HOUR = b.comment("Roughly how often it tries to appear once the cooldown is over.").defineInRange("appearancesPerHour", 30.0D, 0.0D, 600.0D);
        FAKE_JOIN = b.comment("Show '<your name> joined the game' when it arrives.").define("fakeJoinMessages", true);
        SCREEN_FLASH = b.comment("Flash its face over the whole screen when it is right in front of you.").define("screenFlash", true);
        AFFECT_CREATIVE = b.comment("Also appear for players in creative mode.").define("affectCreative", false);
        b.pop();
        SPEC = b.build();
    }

    public static boolean enabled() {
        return get(ENABLED, true);
    }

    public static int graceMinutes() {
        return get(GRACE_MINUTES, 3);
    }

    public static int cooldownSeconds() {
        return get(COOLDOWN_SECONDS, 150);
    }

    public static double appearancesPerHour() {
        return get(APPEARANCES_PER_HOUR, 30.0D);
    }

    public static boolean fakeJoin() {
        return get(FAKE_JOIN, true);
    }

    public static boolean screenFlash() {
        return get(SCREEN_FLASH, true);
    }

    public static boolean affectCreative() {
        return get(AFFECT_CREATIVE, false);
    }

    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return fallback;
        }
    }

    private PTConfig() {
    }
}
