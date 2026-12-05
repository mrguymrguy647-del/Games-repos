package com.buildzero.playertwo;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/**
 * Player Two: something in your singleplayer world that wears your skin.
 */
@Mod(PlayerTwoMod.MODID)
public final class PlayerTwoMod {
    public static final String MODID = "playertwo";
    public static final Logger LOGGER = LogUtils.getLogger();

    public PlayerTwoMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        PTRegistry.ENTITIES.register(modBus);
        PTRegistry.SOUNDS.register(modBus);
        PTRegistry.ITEMS.register(modBus);
        modBus.addListener(PlayerTwoMod::onAttributes);
        modBus.addListener(PlayerTwoMod::onCreativeTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PTConfig.SPEC);
        LOGGER.info("[PlayerTwo] Player2 joined the game");
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(PTRegistry.PLAYER_TWO.get(), PlayerTwoEntity.createAttributes().build());
    }

    private static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(PTRegistry.PLAYER_TWO_SPAWN_EGG);
        }
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
