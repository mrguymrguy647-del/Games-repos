package com.buildzero.core;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/buildzero-common.toml */
public final class CoreConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.BooleanValue NO_MOBS;
    private static final ForgeConfigSpec.BooleanValue LEFTOVERS;
    private static final ForgeConfigSpec.IntValue LEFTOVER_MIN_SECONDS;
    private static final ForgeConfigSpec.IntValue LEFTOVER_MAX_SECONDS;
    private static final ForgeConfigSpec.BooleanValue LOGS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("world");
        NO_MOBS = b.comment("No animals or monsters spawn by themselves. Spawn eggs and commands still work.")
                .define("noMobs", true);
        b.pop();
        b.push("leftovers");
        LEFTOVERS = b.comment("Something hunts before you do: meat and experience show up near you, without a body.")
                .define("enabled", true);
        LEFTOVER_MIN_SECONDS = b.comment("Shortest time between two kills near a player.")
                .defineInRange("minSeconds", 90, 10, 3600);
        LEFTOVER_MAX_SECONDS = b.comment("Longest time between two kills near a player.")
                .defineInRange("maxSeconds", 240, 10, 7200);
        LOGS = b.comment("Pages of the Creator's dev log are sometimes left with the meat.")
                .define("devLogs", true);
        b.pop();
        SPEC = b.build();
    }

    public static boolean noMobs() {
        return get(NO_MOBS, true);
    }

    public static boolean leftovers() {
        return get(LEFTOVERS, true);
    }

    public static int leftoverMinSeconds() {
        return get(LEFTOVER_MIN_SECONDS, 90);
    }

    public static int leftoverMaxSeconds() {
        return Math.max(leftoverMinSeconds(), get(LEFTOVER_MAX_SECONDS, 240));
    }

    public static boolean devLogs() {
        return get(LOGS, true);
    }

    private static <T> T get(ForgeConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return fallback;
        }
    }

    private CoreConfig() {
    }
}
