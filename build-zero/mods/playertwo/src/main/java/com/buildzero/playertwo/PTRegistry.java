package com.buildzero.playertwo;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class PTRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, PlayerTwoMod.MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, PlayerTwoMod.MODID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, PlayerTwoMod.MODID);

    public static final RegistryObject<EntityType<PlayerTwoEntity>> PLAYER_TWO = ENTITIES.register("player_two",
            () -> EntityType.Builder.<PlayerTwoEntity>of(PlayerTwoEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(PlayerTwoMod.MODID + ":player_two"));

    public static final RegistryObject<SoundEvent> REVEAL = sound("reveal");
    public static final RegistryObject<SoundEvent> STATIC = sound("static");
    public static final RegistryObject<SoundEvent> BREATH = sound("breath");

    public static final RegistryObject<Item> PLAYER_TWO_SPAWN_EGG = ITEMS.register("player_two_spawn_egg",
            () -> new ForgeSpawnEggItem(PLAYER_TWO, 0x3B3B3B, 0x000000, new Item.Properties()));

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(PlayerTwoMod.id(name)));
    }

    private PTRegistry() {
    }
}
