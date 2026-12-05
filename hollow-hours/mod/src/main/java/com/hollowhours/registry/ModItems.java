package com.hollowhours.registry;

import com.hollowhours.HollowHours;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, HollowHours.MODID);

    public static final RegistryObject<Item> HOLLOW_SPAWN_EGG = ITEMS.register("hollow_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.HOLLOW, 0x050505, 0xF2F2F2, new Item.Properties()));

    private ModItems() {
    }
}
