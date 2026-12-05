package com.hollowhours.registry;

import com.hollowhours.HollowHours;
import com.hollowhours.entity.HollowEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, HollowHours.MODID);

    /** Tall, thin and silent. About 2.9 blocks high. */
    public static final RegistryObject<EntityType<HollowEntity>> HOLLOW = ENTITIES.register("hollow",
            () -> EntityType.Builder.<HollowEntity>of(HollowEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 2.9F)
                    .clientTrackingRange(10)
                    .fireImmune()
                    .build(HollowHours.MODID + ":hollow"));

    private ModEntities() {
    }
}
