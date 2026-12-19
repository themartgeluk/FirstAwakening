package dev.firstawakening.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

/** Owns the one-shot intro lifecycle; rendering and camera work stay separate. */
public final class IntroController {
    public enum Phase {
        IDLE, OPENING_FADE, EYE_OPEN, FIRST_BLINK, SECOND_BLINK,
        FALLING, LANDING, RETURN_TO_PLAYER, COMPLETE
    }

    private static final IntroController INSTANCE = new IntroController();
    private static final int OPENING_FADE_TICKS = 30;
    private static final int EYE_OPEN_TICKS = 42;
    private static final int BLINK_TICKS = 7;

    private Phase phase = Phase.IDLE;
    private int phaseTicks;
    private boolean worldWasPresent;
    private boolean introConsumedForSession;
    private ClientWorld lastWorld;

    private IntroController() {}
    public static IntroController getInstance() { return INSTANCE; }

    public void tick(MinecraftClient client) {
        ClientWorld currentWorld = client.world;
        if (currentWorld == null) {
            worldWasPresent = false;
            lastWorld = null;
            if (client.getNetworkHandler() == null) resetTransientState();
            return;
        }

        if (!worldWasPresent || currentWorld != lastWorld) {
            worldWasPresent = true;
            lastWorld = currentWorld;
            if (!introConsumedForSession) beginIntro();
        }

        if (phase == Phase.IDLE || phase == Phase.COMPLETE) return;
        phaseTicks++;
        switch (phase) {
            case OPENING_FADE -> advanceAfter(OPENING_FADE_TICKS, Phase.EYE_OPEN);
            case EYE_OPEN -> advanceAfter(EYE_OPEN_TICKS, Phase.FIRST_BLINK);
            case FIRST_BLINK -> advanceAfter(BLINK_TICKS, Phase.SECOND_BLINK);
            case SECOND_BLINK -> advanceAfter(BLINK_TICKS, Phase.FALLING);
            // Camera/physics phases are implemented in later development steps.
            case FALLING, LANDING, RETURN_TO_PLAYER -> { }
            default -> { }
        }
    }

    private void beginIntro() {
        introConsumedForSession = true;
        phase = Phase.OPENING_FADE;
        phaseTicks = 0;
    }

    private void advanceAfter(int duration, Phase next) {
        if (phaseTicks >= duration) {
            phase = next;
            phaseTicks = 0;
        }
    }

    private void resetTransientState() {
        phase = Phase.IDLE;
        phaseTicks = 0;
        worldWasPresent = false;
        lastWorld = null;
        introConsumedForSession = false;
    }

    public Phase getPhase() { return phase; }
    public int getPhaseTicks() { return phaseTicks; }

    public float getFadeProgress() {
        if (phase != Phase.OPENING_FADE) return phase == Phase.IDLE ? 0.0f : 1.0f;
        return Math.min(1.0f, phaseTicks / (float) OPENING_FADE_TICKS);
    }

    public float getBlinkProgress() {
        if (phase != Phase.FIRST_BLINK && phase != Phase.SECOND_BLINK) return 0.0f;
        return Math.min(1.0f, phaseTicks / (float) BLINK_TICKS);
    }
}
