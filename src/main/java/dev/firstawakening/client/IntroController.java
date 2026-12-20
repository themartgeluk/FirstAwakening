package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;

import java.util.UUID;

/** Coordinates the one-shot cinematic, including its steerable landing target. */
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
    private static final int LANDING_TICKS = 18;
    private static final int RETURN_TICKS = 28;
    private static final float FALL_SHAKE = 0.42f;
    private static final float LANDING_SHAKE = 1.35f;
    private static final double FALL_HEIGHT = 72.0;
    private static final float MAX_SIDE_STEER = 4.0f;
    private static final float MAX_FORWARD_STEER = 5.0f;
    private static final float STEER_ACCELERATION = 0.085f;
    private static final float STEER_RESPONSE = 0.18f;
    private static final int WIND_START_LOADING_TICK = LOADING_TICKS - 18;
    private static final double LANDING_CAMERA_DISTANCE = 3.4;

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
    private double landingX, landingY, landingZ;
    private float anchorYaw, anchorPitch;
    private float sideOffset, sideTarget;
    private float forwardOffset, forwardTarget;
    private int fallTicks;
    private int skipHoldTicks;
    private ClientWorld introWorld;
    private float startingHealth;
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
        if (phase != Phase.IDLE && phase != Phase.COMPLETE && lastWorld != null && currentWorld != lastWorld) {
            abortIntro(client);
            return;
        }
        if (!worldWasPresent || currentWorld != lastWorld) {
            worldWasPresent = true;
            lastWorld = currentWorld;
        }
        // Keep the cinematic local and authoritative: remote servers own player movement
        // and may apply anti-cheat corrections to the scripted landing position.
        if (client.getServer() == null && !introConsumedForSession) {
            introConsumedForSession = true;
            phase = Phase.COMPLETE;
            return;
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
        if (client.player == null || !client.player.isAlive() || client.player.hasVehicle()
                || client.player.isSpectator() || client.player.getAbilities().flying
                || client.player.isTouchingWater() || client.player.isInLava()
                || client.player.getHealth() < startingHealth) {
            abortIntro(client);
            return;
        }
        // The intro is a camera sequence, not a physics simulation. Keep the local
        // player stationary and clear accumulated fall damage while it runs.
        client.player.setVelocity(0.0, 0.0, 0.0);
        client.player.fallDistance = 0.0f;

        if (client.options.jumpKey.isPressed()) {
            skipHoldTicks++;
            if (skipHoldTicks >= 10) {
                finishIntroImmediately(client);
                return;
            }
        } else {
            skipHoldTicks = 0;
        }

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
                if (phaseTicks == 1) {
                    stopWind(client);
                    resolveAndApplyLanding(client);
                    // The custom camera is detached, but third-person rendering is enabled
                    // briefly so the local player's actual skin is visible in the shot.
                    client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                }
                sideTarget = 0.0f;
                forwardTarget = 0.0f;
                sideOffset = MathHelper.lerp(0.22f, sideOffset, 0.0f);
                forwardOffset = MathHelper.lerp(0.22f, forwardOffset, 0.0f);
                advanceAfter(LANDING_TICKS, Phase.RETURN_TO_PLAYER);
            }
            case RETURN_TO_PLAYER -> {
                sideOffset = MathHelper.lerp(0.28f, sideOffset, 0.0f);
                forwardOffset = MathHelper.lerp(0.28f, forwardOffset, 0.0f);
                // Hide the local model as the detached camera reaches the first-person eye point.
                if (phaseTicks >= RETURN_TICKS - 6) {
                    client.options.setPerspective(Perspective.FIRST_PERSON);
                }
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
                FirstAwakeningSounds.FALL_WIND_ID, SoundCategory.MASTER, 0.82f, 1.0f,
                SoundInstance.createRandom(), true, 0,
                SoundInstance.AttenuationType.NONE, 0.0, 0.0, 0.0, true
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
        startingHealth = client.player != null ? client.player.getHealth() : 20.0f;
        introWorld = client.world;
        skipHoldTicks = 0;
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
        landingX = client.player.getX();
        landingY = client.player.getY();
        landingZ = client.player.getZ();
        sideOffset = sideTarget = 0.0f;
        forwardOffset = forwardTarget = 0.0f;
        fallTicks = 0;
        cameraActive = true;
    }

    private void updateFall(MinecraftClient client) {
        if (!cameraActive) return;
        fallTicks = Math.min(CAMERA_FALL_TICKS, fallTicks + 1);
        boolean left = client.options.leftKey.isPressed();
        boolean right = client.options.rightKey.isPressed();
        boolean forward = client.options.forwardKey.isPressed();
        boolean back = client.options.backKey.isPressed();
        if (left != right) {
            sideTarget += left ? -STEER_ACCELERATION : STEER_ACCELERATION;
        } else {
            // Release the direction gradually instead of retaining full steering momentum.
            sideTarget = MathHelper.lerp(0.12f, sideTarget, 0.0f);
        }
        sideTarget = MathHelper.clamp(sideTarget, -MAX_SIDE_STEER, MAX_SIDE_STEER);

        if (forward != back) {
            forwardTarget += forward ? STEER_ACCELERATION : -STEER_ACCELERATION;
        } else {
            forwardTarget = MathHelper.lerp(0.12f, forwardTarget, 0.0f);
        }
        forwardTarget = MathHelper.clamp(forwardTarget, -MAX_FORWARD_STEER, MAX_FORWARD_STEER);
        sideOffset = MathHelper.lerp(STEER_RESPONSE, sideOffset, sideTarget);
        forwardOffset = MathHelper.lerp(STEER_RESPONSE, forwardOffset, forwardTarget);
    }

    /** Finds a clear ground position under the steer-selected landing point. */
    private void resolveAndApplyLanding(MinecraftClient client) {
        PlayerEntity player = client.player;
        if (player == null || client.world == null || client.getServer() == null) return;

        double radians = Math.toRadians(anchorYaw);
        double rightX = -Math.cos(radians);
        double rightZ = -Math.sin(radians);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double desiredX = anchorX + rightX * sideOffset + forwardX * forwardOffset;
        double desiredZ = anchorZ + rightZ * sideOffset + forwardZ * forwardOffset;

        BlockPos origin = BlockPos.ofFloored(desiredX, landingY, desiredZ);
        // Prefer the intended spot; if obstructed, search nearby safe columns.
        for (int radius = 0; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int bx = origin.getX() + dx;
                    int bz = origin.getZ() + dz;
                    int topY = client.world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                    double candidateX = desiredX + dx;
                    double candidateZ = desiredZ + dz;
                    double candidateY = topY;
                    BlockPos feetPos = BlockPos.ofFloored(candidateX, candidateY, candidateZ);
                    BlockPos floorPos = feetPos.down();
                    // Only land on a nearby, non-hazardous collision surface.
                    if (Math.abs(candidateY - anchorY) > 6.0) continue;
                    if (!client.world.getFluidState(feetPos).isEmpty()) continue;
                    var floorState = client.world.getBlockState(floorPos);
                    if (floorState.isOf(net.minecraft.block.Blocks.MAGMA_BLOCK)
                            || floorState.isOf(net.minecraft.block.Blocks.CAMPFIRE)
                            || floorState.isOf(net.minecraft.block.Blocks.SOUL_CAMPFIRE)
                            || floorState.isOf(net.minecraft.block.Blocks.CACTUS)
                            || floorState.isOf(net.minecraft.block.Blocks.SWEET_BERRY_BUSH)
                            || floorState.isOf(net.minecraft.block.Blocks.WITHER_ROSE)
                            || floorState.isOf(net.minecraft.block.Blocks.FIRE)
                            || floorState.isOf(net.minecraft.block.Blocks.SOUL_FIRE)) continue;
                    if (floorState.getCollisionShape(client.world, floorPos).isEmpty()) continue;
                    Box destination = player.getBoundingBox().offset(
                            candidateX - player.getX(),
                            candidateY - player.getY(),
                            candidateZ - player.getZ()
                    );
                    if (!client.world.isSpaceEmpty(player, destination)) continue;
                    landingX = candidateX;
                    landingY = candidateY;
                    landingZ = candidateZ;
                    player.setPosition(landingX, landingY, landingZ);
                    player.setVelocity(0.0, 0.0, 0.0);
                    player.setOnGround(true);
                    player.fallDistance = 0.0;
                    syncIntegratedServerLanding(client, player);
                    return;
                }
            }
        }
        // Never force the player into a solid block if no nearby column is clear.
        landingX = player.getX();
        landingY = player.getY();
        landingZ = player.getZ();
    }

    /**
     * In singleplayer, update the integrated server's player too. A client-only
     * position change is not authoritative, even though the client predicts it.
     */
    private void syncIntegratedServerLanding(MinecraftClient client, PlayerEntity player) {
        IntegratedServer server = client.getServer();
        if (server == null) return;

        UUID playerId = player.getUuid();
        double targetX = landingX;
        double targetY = landingY;
        double targetZ = landingZ;
        server.execute(() -> {
            ServerPlayerEntity serverPlayer = server.getPlayerManager().getPlayer(playerId);
            if (serverPlayer == null) return;

            var world = serverPlayer.getEntityWorld();
            BlockPos feetPos = BlockPos.ofFloored(targetX, targetY, targetZ);
            BlockPos floorPos = feetPos.down();
            if (!world.getFluidState(feetPos).isEmpty()) return;
            if (world.getBlockState(floorPos).getCollisionShape(world, floorPos).isEmpty()) return;

            Box destination = serverPlayer.getBoundingBox().offset(
                    targetX - serverPlayer.getX(),
                    targetY - serverPlayer.getY(),
                    targetZ - serverPlayer.getZ()
            );
            if (!world.isSpaceEmpty(serverPlayer, destination)) return;

            serverPlayer.requestTeleport(targetX, targetY, targetZ);
            serverPlayer.setVelocity(0.0, 0.0, 0.0);
            serverPlayer.setOnGround(true);
            serverPlayer.fallDistance = 0.0;
        });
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

    private void abortIntro(MinecraftClient client) {
        stopWind(client);
        restorePerspective(client);
        phase = Phase.COMPLETE;
        phaseTicks = 0;
        cameraActive = false;
        fallTicks = 0;
        skipHoldTicks = 0;
        introWorld = null;
        sideOffset = sideTarget = 0.0f;
        forwardOffset = forwardTarget = 0.0f;
        skipHoldTicks = 0;
        if (client.player != null) {
            client.player.setVelocity(0.0, 0.0, 0.0);
            client.player.fallDistance = 0.0f;
        }
    }

    private void finishIntroImmediately(MinecraftClient client) {
        stopWind(client);
        restorePerspective(client);
        phase = Phase.COMPLETE;
        phaseTicks = 0;
        cameraActive = false;
        fallTicks = 0;
        skipHoldTicks = 0;
        if (client.player != null) {
            client.player.setVelocity(0.0, 0.0, 0.0);
            client.player.fallDistance = 0.0f;
        }
        if (client.world != null) SeenWorldStore.markSeen(client);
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
        sideOffset = sideTarget = 0.0f;
        forwardOffset = forwardTarget = 0.0f;
        stopWind(client);
    }

    public boolean isMovementLocked() { return phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public boolean isCameraActive() { return cameraActive && phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public Phase getPhase() { return phase; }
    public int getPhaseTicks() { return phaseTicks; }
    public float getSkipProgress() { return MathHelper.clamp(skipHoldTicks / 10.0f, 0.0f, 1.0f); }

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

    public double getCameraX(float tickProgress) {
        if (phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double radians = Math.toRadians(anchorYaw);
            double cinematicX = landingX - Math.sin(radians) * LANDING_CAMERA_DISTANCE;
            if (phase == Phase.LANDING) return cinematicX;
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(t, cinematicX, landingX);
        }
        double radians = Math.toRadians(anchorYaw);
        float side = MathHelper.lerp(tickProgress, sideOffset, sideTarget);
        float forward = MathHelper.lerp(tickProgress, forwardOffset, forwardTarget);
        return anchorX - Math.cos(radians) * side - Math.sin(radians) * forward;
    }

    public double getCameraY(float tickProgress) {
        if (phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double cinematicY = landingY + 2.0;
            if (phase == Phase.LANDING) {
                float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
                return cinematicY + 0.18 * Math.sin(t * Math.PI) * (1.0 - t);
            }
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(t, cinematicY, landingY + 1.62);
        }
        float progress = smooth((fallTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f)) / (float) CAMERA_FALL_TICKS);
        return anchorY + FALL_HEIGHT * (1.0 - progress);
    }

    public double getCameraZ(float tickProgress) {
        if (phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double radians = Math.toRadians(anchorYaw);
            double cinematicZ = landingZ + Math.cos(radians) * LANDING_CAMERA_DISTANCE;
            if (phase == Phase.LANDING) return cinematicZ;
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(t, cinematicZ, landingZ);
        }
        double radians = Math.toRadians(anchorYaw);
        float side = MathHelper.lerp(tickProgress, sideOffset, sideTarget);
        float forward = MathHelper.lerp(tickProgress, forwardOffset, forwardTarget);
        return anchorZ - Math.sin(radians) * side + Math.cos(radians) * forward;
    }

    public float getCameraYaw(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING) {
            float impact = (1.0f - smooth(phaseTicks / 6.0f)) * LANDING_SHAKE;
            return anchorYaw + 180.0f
                    + (float) Math.sin(phaseTicks * 1.7f) * impact * 0.16f;
        }
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return lerpAngle(anchorYaw + 180.0f, client.player.getYaw(tickProgress), amount);
        }
        float time = fallTicks + tickProgress;
        float drift = (float) Math.sin(time * 0.065f) * 0.65f;
        float shake = (float) Math.sin(time * 0.82f) * FALL_SHAKE;
        return anchorYaw + drift + shake;
    }

    public float getCameraPitch(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING) {
            float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
            float impact = (1.0f - smooth((phaseTicks + tickProgress) / 6.0f)) * LANDING_SHAKE;
            float settle = (float) Math.cos((phaseTicks + tickProgress) * 1.55f) * impact * 0.55f;
            return MathHelper.lerp(smooth(t), 12.0f, 8.0f) + settle;
        }
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(amount, 8.0f, client.player.getPitch(tickProgress));
        }
        float time = fallTicks + tickProgress;
        return 78.0f + (float) Math.sin(time * 0.045f) * 0.35f
                + (float) Math.cos(time * 0.91f) * FALL_SHAKE * 0.72f;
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