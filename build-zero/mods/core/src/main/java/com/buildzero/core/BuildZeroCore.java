package com.buildzero.core;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * Build Zero core: an empty world where something got to the animals first,
 * and the Creator's dev logs that explain why this build was deleted.
 */
@Mod(BuildZeroCore.MODID)
public final class BuildZeroCore {
    public static final String MODID = "buildzero";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BuildZeroCore() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CoreConfig.SPEC);
        LOGGER.info("[BuildZero] Recovered build loaded. This copy should not exist.");
    }
}
