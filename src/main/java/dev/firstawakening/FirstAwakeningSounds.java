package dev.firstawakening;

import net.minecraft.sound.SoundCategory;

/** Registered custom sound effects used by the first-entry cinematic. */
public final class FirstAwakeningSounds {
    public static final net.minecraft.util.Identifier FALL_WIND_ID =
            net.minecraft.util.Identifier.of(FirstAwakeningClient.MOD_ID, "fall_wind");
    private static final net.minecraft.sound.SoundEvent FALL_WIND_EVENT =
            net.minecraft.sound.SoundEvent.of(FALL_WIND_ID);

    private FirstAwakeningSounds() {}

    public static void register() {
        net.minecraft.registry.Registry.register(
                net.minecraft.registry.Registries.SOUND_EVENT,
                FALL_WIND_ID,
                FALL_WIND_EVENT
        );
    }

    /** Creates a relative looping wind instance with a user-configured volume. */
    public static FallWindSoundInstance createFallWindLoop(float volume) {
        return new FallWindSoundInstance(FALL_WIND_EVENT, volume);
    }
}
