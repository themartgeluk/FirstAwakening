package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;

/**
 * Coordinates the one-shot cinematic. The falling shot is camera-only: the
 * real player stays at the server-authoritative spawn position.
 */
public final class IntroController {
    public enum Phase {
        IDLE, DARKEN, LOADING, REVEAL, EYES_OPEN, FIRST_BLINK,
        BETWEEN_BLINKS, SECOND_BLINK, FALLING, LANDING, RETURN_TO_PLAYER, COMPLETE
    }

    private static final IntroController INSTANCE = new IntroController();
    private static final int DARKEN_TICKS = 24;
    private static final int LOADING_TICKS = 64;
    private static final int REVEAL_TICKS = 42;
    private static final int EYES_OPEN_TICKS = 32;
    private static final int BLINK_TICKS = 9;
    private static final int BETWEEN_BLINKS_TICKS = 22;
    private static final int FALLING_TICKS = 110;
    private static final int CAMERA_FALL_TICKS = REVEAL_TICKS + EYES_OPEN_TICKS
            + BLINK_TICKS + BETWEEN_BLINKS_TICKS + BLINK_TICKS + FALLING_TICKS;
    private static final int LANDING_TICKS = 12;
    private static final int RETURN_TICKS = 24;
    private static final float FALL_SHAKE = 0.42f;
    private static final float LANDING_SHAKE = 1.35f;
    private static final double FALL_HEIGHT = 72.0;
    private static final float MAX_STEER = 2.6f;
    private static final float STEER_ACCELERATION = 0.075f;
    private static final int WIND_START_LOADING_TICK = LOADING_TICKS - 18;

    private Phase phase = Phase.IDLE;
    private int phaseTicks;
    private boolean worldWasPresent;
    private boolean introConsumedForSession;
    private boolean cameraActive;
    private boolean perspectiveOverridden;
    private boolean windStarted;
    private PositionedSoundInstance windSound;
    private ClientWorld lastWorld;
    private double anchorX, anchorY, anchorZ;
    private float anchorYaw, anchorPitch;
    private float steerOffset, steerTarget;
    private int fallTicks;
    private Perspective previousPerspective = Perspective.FIRST_PERSON;

    private IntroController() {}
    public static IntroController getInstance() { return INSTANCE; }

    public void tick(MinecraftClient client) {
        ClientWorld currentWorld = client.world;
        if (currentWorld == null) {
            worldWasPresent = false;
            lastWorld = null;
            if (client.getNetworkHandler() == null) resetTransientState(client);
            return;
        }
        if (!worldWasPresent || currentWorld != lastWorld) {
            worldWasPresent = true;
            lastWorld = currentWorld;
        }
        if (!introConsumedForSession && client.player != null) {
            if (SeenWorldStore.hasSeen(client)) {
                introConsumedForSession = true;
                phase = Phase.COMPLETE;
            } else {
                beginIntro(client);
            }
        }
        if (phase == Phase.IDLE || phase == Phase.COMPLETE) return;

        phaseTicks++;

        switch (phase) {
            case DARKEN -> advanceAfter(DARKEN_TICKS, Phase.LOADING);
            case LOADING -> {
                if (!windStarted && phaseTicks >= WIND_START_LOADING_TICK) {
                    windStarted = true;
                    playWind(client);
                }
                advanceAfter(LOADING_TICKS, Phase.REVEAL);
            }
            case REVEAL -> {
                if (phaseTicks == 1) beginFall(client);
                updateFall(client);
                if (phaseTicks >= REVEAL_TICKS) { phase = Phase.EYES_OPEN; phaseTicks = 0; }
            }
            case EYES_OPEN -> { updateFall(client); advanceAfter(EYES_OPEN_TICKS, Phase.FIRST_BLINK); }
            case FIRST_BLINK -> { updateFall(client); advanceAfter(BLINK_TICKS, Phase.BETWEEN_BLINKS); }
            case BETWEEN_BLINKS -> { updateFall(client); advanceAfter(BETWEEN_BLINKS_TICKS, Phase.SECOND_BLINK); }
            case SECOND_BLINK -> { updateFall(client); advanceAfter(BLINK_TICKS, Phase.FALLING); }
            case FALLING -> { updateFall(client); advanceAfter(FALLING_TICKS, Phase.LANDING); }
            case LANDING -> {
                stopWind(client);
                steerTarget = 0.0f;
                steerOffset = MathHelper.lerp(0.22f, steerOffset, 0.0f);
                advanceAfter(LANDING_TICKS, Phase.RETURN_TO_PLAYER);
            }
            case RETURN_TO_PLAYER -> {
                steerOffset = MathHelper.lerp(0.28f, steerOffset, 0.0f);
                if (phaseTicks >= RETURN_TICKS) {
                    phase = Phase.COMPLETE;
                    phaseTicks = 0;
                    cameraActive = false;
                    SeenWorldStore.markSeen(client);
                    restorePerspective(client);
                    stopWind(client);
                    windStarted = false;
                }
            }
            default -> { }
        }
    }

    private void playWind(MinecraftClient client) {
        if (windSound != null && client.getSoundManager().isPlaying(windSound)) return;
        windSound = new PositionedSoundInstance(
                FirstAwakeningSounds.FALL_WIND_ID,
                SoundCategory.MASTER,
                0.82f,
                1.0f,
                SoundInstance.createRandom(),
                true,
                0,
                SoundInstance.AttenuationType.NONE,
                0.0,
                0.0,
                0.0,
                true
        );
        client.getSoundManager().play(windSound);
    }

    private void stopWind(MinecraftClient client) {
        if (windSound != null) {
            client.getSoundManager().stop(windSound);
            windSound = null;
        }
        windStarted = false;
    }

    private void beginIntro(MinecraftClient client) {
        introConsumedForSession = true;
        previousPerspective = client.options.getPerspective();
        client.options.setPerspective(Perspective.FIRST_PERSON);
        perspectiveOverridden = true;
        phase = Phase.DARKEN;
        phaseTicks = 0;
    }

    private void beginFall(MinecraftClient client) {
        if (client.player == null) return;
        anchorX = client.player.getX();
        anchorY = client.player.getEyeY();
        anchorZ = client.player.getZ();
        anchorYaw = client.player.getYaw();
        anchorPitch = client.player.getPitch();
        steerOffset = 0.0f;
        steerTarget = 0.0f;
        fallTicks = 0;
        cameraActive = true;
    }

    private void updateFall(MinecraftClient client) {
        if (!cameraActive) return;
        fallTicks = Math.min(CAMERA_FALL_TICKS, fallTicks + 1);
        boolean left = client.options.leftKey.isPressed();
        boolean right = client.options.rightKey.isPressed();
        if (left != right) {
            steerTarget += left ? -STEER_ACCELERATION : STEER_ACCELERATION;
            steerTarget = MathHelper.clamp(steerTarget, -MAX_STEER, MAX_STEER);
        }
        steerOffset = MathHelper.lerp(0.16f, steerOffset, steerTarget);
    }

    private void advanceAfter(int duration, Phase next) {
        if (phaseTicks >= duration) { phase = next; phaseTicks = 0; }
    }

    private void restorePerspective(MinecraftClient client) {
        if (perspectiveOverridden && client.options != null) {
            client.options.setPerspective(previousPerspective);
            perspectiveOverridden = false;
        }
    }

    private void resetTransientState(MinecraftClient client) {
        restorePerspective(client);
        phase = Phase.IDLE;
        phaseTicks = 0;
        worldWasPresent = false;
        lastWorld = null;
        introConsumedForSession = false;
        cameraActive = false;
        fallTicks = 0;
        steerOffset = 0.0f;
        steerTarget = 0.0f;
        stopWind(client);
    }

    public boolean isMovementLocked() { return phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public boolean isCameraActive() { return cameraActive && phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public Phase getPhase() { return phase; }
    public int getPhaseTicks() { return phaseTicks; }

    public float getOverlayAlpha() {
        return switch (phase) {
            case DARKEN -> smooth(phaseTicks / (float) DARKEN_TICKS);
            case LOADING -> 1.0f;
            case REVEAL -> 1.0f - smooth(phaseTicks / (float) REVEAL_TICKS);
            case FIRST_BLINK, SECOND_BLINK -> blink(phaseTicks / (float) BLINK_TICKS);
            case LANDING -> 0.16f * (1.0f - smooth(phaseTicks / (float) LANDING_TICKS));
            default -> 0.0f;
        };
    }

    public float getLoadingProgress() {
        if (phase != Phase.LOADING) return 0.0f;
        return Math.min(1.0f, phaseTicks / (float) LOADING_TICKS);
    }

    public double getCameraX() {
        double radians = Math.toRadians(anchorYaw);
        float landingPush = getLandingPush();
        return anchorX + Math.cos(radians) * (steerOffset + landingPush);
    }
    public double getCameraY(float tickProgress) {
        float progress = smooth((fallTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f)) / (float) CAMERA_FALL_TICKS);
        double y = anchorY + FALL_HEIGHT * (1.0f - progress);
        if (phase == Phase.LANDING) {
            float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
            y += 0.10 * Math.sin(t * Math.PI) * (1.0 - t);
        }
        return y;
    }
    public double getCameraZ() {
        double radians = Math.toRadians(anchorYaw);
        float landingPush = getLandingPush();
        return anchorZ + Math.sin(radians) * (steerOffset + landingPush);
    }

    private float getLandingPush() {
        if (phase != Phase.LANDING) return 0.0f;
        float t = smooth(phaseTicks / (float) LANDING_TICKS);
        return 0.32f * (1.0f - t);
    }
    public float getCameraYaw(MinecraftClient client, float tickProgress) {
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth(phaseTicks / (float) RETURN_TICKS);
            return lerpAngle(anchorYaw, client.player.getYaw(tickProgress), amount);
        }
        boolean falling = phase == Phase.REVEAL || phase == Phase.EYES_OPEN || phase == Phase.FIRST_BLINK
                || phase == Phase.BETWEEN_BLINKS || phase == Phase.SECOND_BLINK || phase == Phase.FALLING;
        float time = fallTicks + tickProgress;
        float drift = falling ? (float) Math.sin(time * 0.065f) * 0.65f : 0.0f;
        float shake = falling ? (float) Math.sin(time * 0.82f) * FALL_SHAKE : 0.0f;
        if (phase == Phase.LANDING) {
            float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
            shake = (float) Math.sin((phaseTicks + tickProgress) * 2.4f) * LANDING_SHAKE * (1.0f - smooth(t));
        }
        return anchorYaw + drift + shake;
    }
    public float getCameraPitch(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING) {
            float amount = smooth(phaseTicks / (float) LANDING_TICKS);
            return MathHelper.lerp(amount, 78.0f, anchorPitch);
        }
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth(phaseTicks / (float) RETURN_TICKS);
            return MathHelper.lerp(amount, anchorPitch, client.player.getPitch(tickProgress));
        }
        float time = fallTicks + tickProgress;
        float fallSway = (float) Math.sin(time * 0.045f) * 0.35f;
        float fallShake = (float) Math.cos(time * 0.91f) * FALL_SHAKE * 0.72f;
        if (phase == Phase.LANDING) {
            float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
            float impact = (float) Math.sin((phaseTicks + tickProgress) * 2.8f) * LANDING_SHAKE * (1.0f - smooth(t));
            return 78.0f + impact;
        }
        return 78.0f + fallSway + fallShake;
    }
    private static float lerpAngle(float start, float end, float amount) {
        return start + MathHelper.wrapDegrees(end - start) * amount;
    }
    private static float smooth(float value) {
        float t = MathHelper.clamp(value, 0.0f, 1.0f);
        return t * t * (3.0f - 2.0f * t);
    }
    private static float blink(float value) {
        float t = MathHelper.clamp(value, 0.0f, 1.0f);
        return 1.0f - Math.abs(2.0f * t - 1.0f);
    }
}