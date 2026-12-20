package dev.firstawakening;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Registered custom sound effects used by the first-entry cinematic. */
public final class FirstAwakeningSounds {
    public static final Identifier FALL_WIND_ID = Identifier.of(FirstAwakeningClient.MOD_ID, "fall_wind");
    public static final SoundEvent FALL_WIND = SoundEvent.of(FALL_WIND_ID);

    private FirstAwakeningSounds() {}

    public static void register() {
        Registry.register(Registries.SOUND_EVENT, FALL_WIND_ID, FALL_WIND);
    }
}