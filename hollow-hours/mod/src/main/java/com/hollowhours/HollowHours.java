package com.hollowhours;

import com.hollowhours.config.HollowConfig;
import com.hollowhours.entity.HollowEntity;
import com.hollowhours.registry.ModEntities;
import com.hollowhours.registry.ModItems;
import com.hollowhours.registry.ModSounds;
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
 * Hollow Hours core: a fear system, a scare "director" and The Hollow.
 */
@Mod(HollowHours.MODID)
public final class HollowHours {
    public static final String MODID = "hollowhours";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HollowHours() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(modBus);
        ModSounds.SOUNDS.register(modBus);
        ModItems.ITEMS.register(modBus);
        modBus.addListener(HollowHours::onAttributes);
        modBus.addListener(HollowHours::onCreativeTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, HollowConfig.SPEC);
        LOGGER.info("[HollowHours] Something is listening.");
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(ModEntities.HOLLOW.get(), HollowEntity.createAttributes().build());
    }

    private static void onCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.HOLLOW_SPAWN_EGG);
        }
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MODID, path);
    }
}
