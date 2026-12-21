package dev.firstawakening;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.random.Random;

/** A client-only looping wind sound with smooth fade-in and fade-out. */
public final class FallWindSoundInstance extends MovingSoundInstance {
    private static final int FADE_IN_TICKS = 12;
    private static final int FADE_OUT_TICKS = 10;
    private final float targetVolume;
    private int fadeTicks;
    private boolean ending;

    public FallWindSoundInstance(SoundEvent event, float volume) {
        super(event, SoundCategory.PLAYERS, Random.create());
        this.targetVolume = Math.max(0.0f, Math.min(1.0f, volume));
        // Avoid starting the sound at zero volume, which may be discarded.
        this.volume = Math.max(0.01f, this.targetVolume / FADE_IN_TICKS);
        this.pitch = 1.0f;
        this.repeat = true;
        this.repeatDelay = 0;
        this.attenuationType = SoundInstance.AttenuationType.NONE;
        this.relative = true;
    }

    public void fadeOut() {
        if (!ending) {
            ending = true;
            fadeTicks = 0;
        }
    }

    @Override
    public void tick() {
        if (ending) {
            fadeTicks++;
            this.volume = targetVolume * Math.max(0.0f, 1.0f - fadeTicks / (float) FADE_OUT_TICKS);
            if (fadeTicks >= FADE_OUT_TICKS) setDone();
        } else {
            fadeTicks = Math.min(FADE_IN_TICKS, fadeTicks + 1);
            this.volume = targetVolume * fadeTicks / (float) FADE_IN_TICKS;
        }
    }
}
