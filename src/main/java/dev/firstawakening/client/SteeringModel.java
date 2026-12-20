package dev.firstawakening.client;

/**
 * Render-interpolated steering. The simulation advances small velocity steps on
 * client ticks, while the camera interpolates between the previous and current
 * positions each rendered frame to avoid visible 20 Hz snapping.
 */
public final class SteeringModel {
    private static final float MAX_SIDE = 4.0f;
    private static final float MAX_FORWARD = 5.0f;
    private static final float SIDE_ACCELERATION = 0.012f;
    private static final float FORWARD_ACCELERATION = 0.014f;
    private static final float MAX_SIDE_SPEED = 0.14f;
    private static final float MAX_FORWARD_SPEED = 0.16f;
    private static final float DRAG = 0.72f;
    private static final float RETURN_FORCE = 0.035f;

    private float sideOffset, previousSideOffset, sideVelocity;
    private float forwardOffset, previousForwardOffset, forwardVelocity;

    public void tick(boolean left, boolean right, boolean forward, boolean back) {
        previousSideOffset = sideOffset;
        previousForwardOffset = forwardOffset;

        sideVelocity = updateVelocity(sideVelocity, sideOffset, left, right,
                SIDE_ACCELERATION, MAX_SIDE_SPEED);
        forwardVelocity = updateVelocity(forwardVelocity, forwardOffset, back, forward,
                FORWARD_ACCELERATION, MAX_FORWARD_SPEED);

        sideOffset = clamp(sideOffset + sideVelocity, -MAX_SIDE, MAX_SIDE);
        forwardOffset = clamp(forwardOffset + forwardVelocity, -MAX_FORWARD, MAX_FORWARD);
        if (Math.abs(sideOffset) >= MAX_SIDE) sideVelocity = 0.0f;
        if (Math.abs(forwardOffset) >= MAX_FORWARD) forwardVelocity = 0.0f;
    }

    private static float updateVelocity(float velocity, float offset, boolean negative,
                                        boolean positive, float acceleration, float maxSpeed) {
        if (negative != positive) {
            velocity += negative ? -acceleration : acceleration;
        } else {
            velocity = (velocity - offset * RETURN_FORCE) * DRAG;
        }
        return clamp(velocity, -maxSpeed, maxSpeed);
    }

    public void center(float response) {
        float amount = clamp(response, 0.0f, 1.0f);
        previousSideOffset = sideOffset;
        previousForwardOffset = forwardOffset;
        sideOffset += (0.0f - sideOffset) * amount;
        forwardOffset += (0.0f - forwardOffset) * amount;
        sideVelocity *= 1.0f - amount;
        forwardVelocity *= 1.0f - amount;
        if (amount >= 1.0f) reset();
    }

    public float interpolatedSide(float tickProgress) {
        return lerp(clamp(tickProgress, 0.0f, 1.0f), previousSideOffset, sideOffset);
    }

    public float interpolatedForward(float tickProgress) {
        return lerp(clamp(tickProgress, 0.0f, 1.0f), previousForwardOffset, forwardOffset);
    }

    public float sideOffset() { return sideOffset; }
    public float forwardOffset() { return forwardOffset; }

    public void reset() {
        sideOffset = previousSideOffset = sideVelocity = 0.0f;
        forwardOffset = previousForwardOffset = forwardVelocity = 0.0f;
    }

    private static float lerp(float amount, float start, float end) {
        return start + amount * (end - start);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
