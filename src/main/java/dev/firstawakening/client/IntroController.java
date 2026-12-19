package dev.firstawakening.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;

/** Owns the one-shot intro lifecycle; rendering and camera work stay separate. */
public final class IntroController {
    public enum Phase {
        IDLE, DARKEN, LOADING, REVEAL, EYES_OPEN, FIRST_BLINK,
        BETWEEN_BLINKS, SECOND_BLINK, FALLING, LANDING, RETURN_TO_PLAYER, COMPLETE
    }

    private static final IntroController INSTANCE = new IntroController();
    private static final int DARKEN_TICKS = 24;
    private static final int LOADING_TICKS = 64;
    private static final int REVEAL_TICKS = 42;
    private static final int EYES_OPEN_TICKS = 28;
    private static final int BLINK_TICKS = 8;
    private static final int BETWEEN_BLINKS_TICKS = 22;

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
            case DARKEN -> advanceAfter(DARKEN_TICKS, Phase.LOADING);
            case LOADING -> advanceAfter(LOADING_TICKS, Phase.REVEAL);
            case REVEAL -> advanceAfter(REVEAL_TICKS, Phase.EYES_OPEN);
            case EYES_OPEN -> advanceAfter(EYES_OPEN_TICKS, Phase.FIRST_BLINK);
            case FIRST_BLINK -> advanceAfter(BLINK_TICKS, Phase.BETWEEN_BLINKS);
            case BETWEEN_BLINKS -> advanceAfter(BETWEEN_BLINKS_TICKS, Phase.SECOND_BLINK);
            case SECOND_BLINK -> advanceAfter(BLINK_TICKS, Phase.FALLING);
            // Camera/physics phases are reserved for the next implementation stage.
            case FALLING, LANDING, RETURN_TO_PLAYER -> { }
            default -> { }
        }
    }

    private void beginIntro() {
        introConsumedForSession = true;
        phase = Phase.DARKEN;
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

    public float getOverlayAlpha() {
        return switch (phase) {
            case DARKEN -> smooth(phaseTicks / (float) DARKEN_TICKS);
            case LOADING -> 1.0f;
            case REVEAL -> 1.0f - smooth(phaseTicks / (float) REVEAL_TICKS);
            case FIRST_BLINK, SECOND_BLINK -> blink(phaseTicks / (float) BLINK_TICKS);
            default -> 0.0f;
        };
    }

    public float getLoadingProgress() {
        if (phase != Phase.LOADING) return 0.0f;
        return Math.min(1.0f, phaseTicks / (float) LOADING_TICKS);
    }

    private static float smooth(float value) {
        float t = Math.max(0.0f, Math.min(1.0f, value));
        return t * t * (3.0f - 2.0f * t);
    }

    private static float blink(float value) {
        float t = Math.max(0.0f, Math.min(1.0f, value));
        return 1.0f - Math.abs(2.0f * t - 1.0f);
    }
}
