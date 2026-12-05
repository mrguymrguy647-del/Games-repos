package com.hollowhours.registry;

import com.hollowhours.HollowHours;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, HollowHours.MODID);

    public static final RegistryObject<SoundEvent> HEARTBEAT = register("fear.heartbeat");
    public static final RegistryObject<SoundEvent> WHISPER = register("fear.whisper");
    public static final RegistryObject<SoundEvent> BREATH = register("fear.breath");
    public static final RegistryObject<SoundEvent> KNOCK = register("event.knock");
    public static final RegistryObject<SoundEvent> STINGER = register("event.stinger");
    public static final RegistryObject<SoundEvent> HOLLOW_SCREAM = register("hollow.scream");
    public static final RegistryObject<SoundEvent> HOLLOW_VANISH = register("hollow.vanish");
    public static final RegistryObject<SoundEvent> HOLLOW_DRONE = register("hollow.drone");

    private static RegistryObject<SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HollowHours.id(name)));
    }

    private ModSounds() {
    }
}
