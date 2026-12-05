package com.buildzero.oldworld;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Old World: Build Zero looks like 2009. Flat, simple block textures, a pale haze, no clouds.
 * Most of this mod is its resource pack; the code only tints the fog.
 */
@Mod(OldWorldMod.MODID)
public final class OldWorldMod {
    public static final String MODID = "buildzero_oldworld";
    public static final Logger LOGGER = LogUtils.getLogger();

    public OldWorldMod() {
        LOGGER.info("[OldWorld] Loading textures from May 2009.");
    }
}
