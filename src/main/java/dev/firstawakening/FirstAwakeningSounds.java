package dev.firstawakening;

import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.random.Random;

/** Registered custom sound effects used by the first-entry cinematic. */
public final class FirstAwakeningSounds {
    public static final net.minecraft.util.Identifier FALL_WIND_ID =
            net.minecraft.util.Identifier.of(FirstAwakeningClient.MOD_ID, "fall_wind");

    private FirstAwakeningSounds() {}

    public static void register() {
        net.minecraft.registry.Registry.register(
                net.minecraft.registry.Registries.SOUND_EVENT,
                FALL_WIND_ID,
                net.minecraft.sound.SoundEvent.of(FALL_WIND_ID)
        );
    }

    /** Creates one relative, repeat-enabled sound instance for the whole fall. */
    public static SoundInstance createFallWindLoop() {
        return new PositionedSoundInstance(
                FALL_WIND_ID,
                SoundCategory.PLAYERS,
                0.82f,
                1.0f,
                Random.create(),
                true,
                0,
                SoundInstance.AttenuationType.NONE,
                0.0,
                0.0,
                0.0,
                true
        );
    }
}