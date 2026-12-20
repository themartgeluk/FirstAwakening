package dev.firstawakening.client;

public final class SteeringModel {
    private static final float MAX_SIDE = 4.0f;
    private static final float MAX_FORWARD = 5.0f;
    private static final float ACCELERATION = 0.085f;
    private static final float RELEASE = 0.12f;
    private static final float RESPONSE = 0.18f;

    private float sideOffset;
    private float sideTarget;
    private float forwardOffset;
    private float forwardTarget;

    public void tick(boolean left, boolean right, boolean forward, boolean back) {
        sideTarget = accelerateAxis(sideTarget, left, right, MAX_SIDE);
        forwardTarget = accelerateAxis(forwardTarget, back, forward, MAX_FORWARD);
        sideOffset = lerp(RESPONSE, sideOffset, sideTarget);
        forwardOffset = lerp(RESPONSE, forwardOffset, forwardTarget);
    }

    private static float accelerateAxis(float target, boolean negative, boolean positive, float limit) {
        if (negative != positive) target += negative ? -ACCELERATION : ACCELERATION;
        else target = lerp(RELEASE, target, 0.0f);
        return clamp(target, -limit, limit);
    }

    public void center(float response) {
        sideTarget = lerp(response, sideTarget, 0.0f);
        forwardTarget = lerp(response, forwardTarget, 0.0f);
        sideOffset = lerp(response, sideOffset, 0.0f);
        forwardOffset = lerp(response, forwardOffset, 0.0f);
    }

    public float interpolatedSide(float tickProgress) {
        return lerp(clamp(tickProgress, 0.0f, 1.0f), sideOffset, sideTarget);
    }

    public float interpolatedForward(float tickProgress) {
        return lerp(clamp(tickProgress, 0.0f, 1.0f), forwardOffset, forwardTarget);
    }

    public float sideOffset() { return sideOffset; }
    public float forwardOffset() { return forwardOffset; }

    public void reset() {
        sideOffset = sideTarget = 0.0f;
        forwardOffset = forwardTarget = 0.0f;
    }

    private static float lerp(float amount, float start, float end) {
        return start + amount * (end - start);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
