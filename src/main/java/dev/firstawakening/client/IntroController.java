package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningSounds;
import dev.firstawakening.FallWindSoundInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Heightmap;
import net.minecraft.sound.SoundEvents;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.random.Random;

import java.util.UUID;

/** Coordinates the one-shot cinematic, including its steerable landing target. */
public final class IntroController {
    public enum Phase {
        IDLE, DARKEN, LOADING, REVEAL, EYES_OPEN, FIRST_BLINK,
        BETWEEN_BLINKS, SECOND_BLINK, FALLING, LANDING_EMPTY, LANDING, RETURN_TO_PLAYER, COMPLETE
    }

    private static final IntroController INSTANCE = new IntroController();
    private static final int DARKEN_TICKS = 24;
    private static final int LOADING_TICKS = 60;
    private static final int REVEAL_TICKS = 50;
    private static final int EYES_OPEN_TICKS = 24;
    private static final int BLINK_TICKS = 12;
    private static final int BETWEEN_BLINKS_TICKS = 14;
    private static final int FALLING_TICKS = 400;
    private static final int CAMERA_FALL_TICKS = REVEAL_TICKS + EYES_OPEN_TICKS
            + BLINK_TICKS + BETWEEN_BLINKS_TICKS + BLINK_TICKS + FALLING_TICKS;
    private static final int LANDING_EMPTY_TICKS = 100;
    private static final int LANDING_TICKS = 45;
    private static final int LANDING_FALL_TICKS = 28;
    private static final int RETURN_TICKS = 28;
    private static final float FALL_SHAKE = 0.42f;
    private static final float LANDING_SHAKE = 1.35f;
    private static final double FALL_HEIGHT = 320.0;
    private static final int WIND_START_LOADING_TICK = 1;
    private static final double LANDING_CAMERA_DISTANCE = 3.4;

    private Phase phase = Phase.IDLE;
    private int phaseTicks;
    private boolean worldWasPresent;
    private boolean introConsumedForSession;
    private boolean cameraActive;
    private boolean perspectiveOverridden;
    private boolean windStarted;
    private int windCheckTicks;
    private boolean windRetryAttempted;
    private FallWindSoundInstance windSound;
    private ClientWorld lastWorld;
    private double anchorX, anchorY, anchorZ;
    private double landingX, landingY, landingZ;
    private float anchorYaw, anchorPitch;
    private final SteeringModel steering = new SteeringModel();
    private int fallTicks;
    private int skipHoldTicks;
    private float lastHealth;
    private float lastAbsorption;
    private Perspective previousPerspective = Perspective.FIRST_PERSON;

    private IntroController() {}
    public static IntroController getInstance() { return INSTANCE; }

    public void tick(MinecraftClient client) {
        ClientWorld currentWorld = client.world;
        if (currentWorld == null) {
            if (phase != Phase.IDLE && phase != Phase.COMPLETE) abortIntro(client);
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
        if (!introConsumedForSession && client.player != null) {
            if (!IntroConfig.introEnabled() || SeenWorldStore.hasSeen(client)) {
                dev.firstawakening.FirstAwakeningClient.LOGGER.info("Intro skipped: disabled in config or already seen in this world.");
                introConsumedForSession = true;
                phase = Phase.COMPLETE;
            } else {
                beginIntro(client);
            }
        }
        if (phase == Phase.IDLE || phase == Phase.COMPLETE) return;
        if (client.player == null || !client.player.isAlive() || client.player.hasVehicle()
                || client.player.isSpectator() || client.player.getAbilities().flying
                || client.player.isTouchingWater() || client.player.isInLava() || client.player.isOnFire()
                || client.player.getHealth() < lastHealth
                || client.player.getAbsorptionAmount() < lastAbsorption) {
            dev.firstawakening.FirstAwakeningClient.LOGGER.warn("Intro aborted: player state changed (alive={}, spectator={}, flying={}, water={}, lava={}, fire={}, health={}, previousHealth={}, absorption={}, previousAbsorption={})",
                    client.player != null && client.player.isAlive(),
                    client.player != null && client.player.isSpectator(),
                    client.player != null && client.player.getAbilities().flying,
                    client.player != null && client.player.isTouchingWater(),
                    client.player != null && client.player.isInLava(),
                    client.player != null && client.player.isOnFire(),
                    client.player == null ? 0 : client.player.getHealth(), lastHealth,
                    client.player == null ? 0 : client.player.getAbsorptionAmount(), lastAbsorption);
            abortIntro(client);
            return;
        }
        lastHealth = client.player.getHealth();
        lastAbsorption = client.player.getAbsorptionAmount();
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
                checkWindPlayback(client);
                advanceAfter(LOADING_TICKS, Phase.REVEAL);
            }
            case REVEAL -> {
                updateFall(client);
                if (phaseTicks >= REVEAL_TICKS) { phase = Phase.EYES_OPEN; phaseTicks = 0; }
            }
            case EYES_OPEN -> { updateFall(client); advanceAfter(EYES_OPEN_TICKS, Phase.FIRST_BLINK); }
            case FIRST_BLINK -> { updateFall(client); advanceAfter(BLINK_TICKS, Phase.BETWEEN_BLINKS); }
            case BETWEEN_BLINKS -> { updateFall(client); advanceAfter(BETWEEN_BLINKS_TICKS, Phase.SECOND_BLINK); }
            case SECOND_BLINK -> { updateFall(client); advanceAfter(BLINK_TICKS, Phase.FALLING); }
            case FALLING -> { updateFall(client); advanceAfter(FALLING_TICKS, Phase.LANDING_EMPTY); }
            case LANDING_EMPTY -> {
                if (phaseTicks == 1) {
                    stopWind(client);
                    resolveAndApplyLanding(client);
                    client.options.setPerspective(Perspective.FIRST_PERSON);
                }
                steering.center(0.22f);
                advanceAfter(LANDING_EMPTY_TICKS, Phase.LANDING);
            }
            case LANDING -> {
                if (phaseTicks == 1) {
                    client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                }
                if (phaseTicks == LANDING_FALL_TICKS && client.player != null) {
                    client.getSoundManager().play(new PositionedSoundInstance(
                            SoundEvents.ENTITY_PLAYER_BIG_FALL,
                            SoundCategory.MASTER,
                            0.9f,
                            0.92f,
                            Random.create(),
                            landingX,
                            landingY,
                            landingZ
                    ));
                }
                steering.center(0.22f);
                advanceAfter(LANDING_TICKS, Phase.RETURN_TO_PLAYER);
            }
            case RETURN_TO_PLAYER -> {
                steering.center(0.28f);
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
        windSound = FirstAwakeningSounds.createFallWindLoop(IntroConfig.windVolume());
        client.getSoundManager().play(windSound);
        windCheckTicks = 0;
        dev.firstawakening.FirstAwakeningClient.LOGGER.info(
                "Started cinematic wind (volume={}); resource present={}",
                IntroConfig.windVolume(), client.getResourceManager().getResource(
                        net.minecraft.util.Identifier.of("firstawakening", "sounds/fall_wind.ogg")).isPresent());
    }

    private void checkWindPlayback(MinecraftClient client) {
        if (windSound == null || ++windCheckTicks != 20) return;
        boolean playing = client.getSoundManager().isPlaying(windSound);
        dev.firstawakening.FirstAwakeningClient.LOGGER.info("Cinematic wind playback after 20 ticks: {}", playing);
        if (!playing && !windRetryAttempted) {
            windRetryAttempted = true;
            dev.firstawakening.FirstAwakeningClient.LOGGER.warn("Wind playback stopped; retrying once.");
            playWind(client);
        }
    }

    private void stopWind(MinecraftClient client) {
        if (windSound != null) {
            windSound.fadeOut();
            windSound = null;
        }
        windStarted = false;
        windRetryAttempted = false;
        windCheckTicks = 0;
    }

    private void beginIntro(MinecraftClient client) {
        introConsumedForSession = true;
        previousPerspective = client.options.getPerspective();
        lastHealth = client.player != null ? client.player.getHealth() : 20.0f;
        lastAbsorption = client.player != null ? client.player.getAbsorptionAmount() : 0.0f;
        skipHoldTicks = 0;
        client.options.setPerspective(Perspective.FIRST_PERSON);
        perspectiveOverridden = true;
        phase = Phase.DARKEN;
        phaseTicks = 0;
        // Activate the elevated camera before the first visible frame.
        beginFall(client);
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
        steering.reset();
        fallTicks = 0;
        cameraActive = true;
    }

    private void updateFall(MinecraftClient client) {
        if (!cameraActive) return;
        checkWindPlayback(client);
        fallTicks = Math.min(CAMERA_FALL_TICKS, fallTicks + 1);
        steering.tick(
                client.options.leftKey.isPressed(),
                client.options.rightKey.isPressed(),
                client.options.forwardKey.isPressed(),
                client.options.backKey.isPressed()
        );
    }

    /** Finds a clear ground position under the steer-selected landing point. */
    private void resolveAndApplyLanding(MinecraftClient client) {
        PlayerEntity player = client.player;
        if (player == null || client.world == null) return;

        double radians = Math.toRadians(anchorYaw);
        double rightX = -Math.cos(radians);
        double rightZ = -Math.sin(radians);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double desiredX = anchorX + rightX * steering.sideOffset() + forwardX * steering.forwardOffset();
        double desiredZ = anchorZ + rightZ * steering.sideOffset() + forwardZ * steering.forwardOffset();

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
                    BlockPos headPos = feetPos.up();
                    if (!client.world.getFluidState(feetPos).isEmpty()
                            || !client.world.getFluidState(headPos).isEmpty()) continue;
                    if (isHazardousLandingBlock(client.world.getBlockState(floorPos))
                            || isHazardousLandingBlock(client.world.getBlockState(feetPos))
                            || isHazardousLandingBlock(client.world.getBlockState(headPos))) continue;
                    var floorState = client.world.getBlockState(floorPos);
                    if (floorState.getCollisionShape(client.world, floorPos).isEmpty()) continue;
                    Box destination = player.getBoundingBox().offset(
                            candidateX - player.getX(),
                            candidateY - player.getY(),
                            candidateZ - player.getZ()
                    );
                    if (!client.world.isSpaceEmpty(player, destination)) continue;
                    if (client.getServer() == null) {
                        // Remote servers remain authoritative: play the landing shot at the
                        // current server-approved position instead of client-side teleporting.
                        landingX = player.getX();
                        landingY = player.getY();
                        landingZ = player.getZ();
                    } else {
                        landingX = candidateX;
                        landingY = candidateY;
                        landingZ = candidateZ;
                        player.setPosition(landingX, landingY, landingZ);
                        player.setVelocity(0.0, 0.0, 0.0);
                        player.setOnGround(true);
                        player.fallDistance = 0.0;
                        syncIntegratedServerLanding(client, player);
                    }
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
            BlockPos headPos = feetPos.up();
            if (!world.getFluidState(feetPos).isEmpty() || !world.getFluidState(headPos).isEmpty()) return;
            if (isHazardousLandingBlock(world.getBlockState(floorPos))
                    || isHazardousLandingBlock(world.getBlockState(feetPos))
                    || isHazardousLandingBlock(world.getBlockState(headPos))) return;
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

    private static boolean isHazardousLandingBlock(net.minecraft.block.BlockState state) {
        return state.isOf(net.minecraft.block.Blocks.MAGMA_BLOCK)
                || state.isOf(net.minecraft.block.Blocks.CAMPFIRE)
                || state.isOf(net.minecraft.block.Blocks.SOUL_CAMPFIRE)
                || state.isOf(net.minecraft.block.Blocks.CACTUS)
                || state.isOf(net.minecraft.block.Blocks.SWEET_BERRY_BUSH)
                || state.isOf(net.minecraft.block.Blocks.WITHER_ROSE)
                || state.isOf(net.minecraft.block.Blocks.FIRE)
                || state.isOf(net.minecraft.block.Blocks.SOUL_FIRE)
                || state.isOf(net.minecraft.block.Blocks.POINTED_DRIPSTONE);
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
        steering.reset();
        if (client.player != null) {
            // Preserve knockback or other legitimate motion when aborting due to damage.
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
        steering.reset();
        stopWind(client);
    }

    public boolean isMovementLocked() { return phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public boolean isCameraActive() { return cameraActive && phase != Phase.IDLE && phase != Phase.COMPLETE; }
    public Phase getPhase() { return phase; }
    public int getPhaseTicks() { return phaseTicks; }
    public float getSkipProgress() { return MathHelper.clamp(skipHoldTicks / 10.0f, 0.0f, 1.0f); }

    public float getOverlayAlpha(float tickProgress) {
        float time = phaseTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f);
        return switch (phase) {
            case DARKEN -> smooth(time / (float) DARKEN_TICKS);
            case LOADING -> 1.0f;
            case REVEAL -> 0.0f;
            case FIRST_BLINK, SECOND_BLINK -> 0.0f;
            case LANDING -> 0.16f * (1.0f - smooth(time / (float) LANDING_TICKS));
            default -> 0.0f;
        };
    }

    /** Eyelid closure, independent of the full-screen transition fade. */
    public float getEyelidClosure(float tickProgress) {
        float time = phaseTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f);
        return switch (phase) {
            case REVEAL -> 1.0f - smooth(time / (float) REVEAL_TICKS);
            case FIRST_BLINK, SECOND_BLINK -> blink(time / (float) BLINK_TICKS);
            default -> 0.0f;
        };
    }

    public float getLoadingProgress(float tickProgress) {
        if (phase != Phase.LOADING) return 0.0f;
        return Math.min(1.0f, (phaseTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f)) / (float) LOADING_TICKS);
    }

    public double getCameraX(float tickProgress) {
        if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double radians = Math.toRadians(anchorYaw);
            double cinematicX = landingX - Math.sin(radians) * LANDING_CAMERA_DISTANCE;
            if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING) return cinematicX;
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(t, cinematicX, landingX);
        }
        double radians = Math.toRadians(anchorYaw);
        float side = steering.interpolatedSide(tickProgress);
        float forward = steering.interpolatedForward(tickProgress);
        return anchorX - Math.cos(radians) * side - Math.sin(radians) * forward;
    }

    public double getCameraY(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double cinematicY = landingY + 1.15;
            if (phase == Phase.LANDING_EMPTY) return landingY + 1.15;
            if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING) {
                float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
                return cinematicY;
            }
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            double playerEyeY = client.player != null ? client.player.getEyeY() : landingY + 1.62;
            return MathHelper.lerp(t, cinematicY, playerEyeY);
        }
        float progress = MathHelper.clamp((fallTicks + MathHelper.clamp(tickProgress, 0.0f, 1.0f)) / (float) CAMERA_FALL_TICKS, 0.0f, 1.0f);
        return anchorY + FALL_HEIGHT * (1.0 - progress * progress);
    }

    public double getCameraZ(float tickProgress) {
        if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING || phase == Phase.RETURN_TO_PLAYER) {
            double radians = Math.toRadians(anchorYaw);
            double cinematicZ = landingZ + Math.cos(radians) * LANDING_CAMERA_DISTANCE;
            if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING) return cinematicZ;
            float t = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(t, cinematicZ, landingZ);
        }
        double radians = Math.toRadians(anchorYaw);
        float side = steering.interpolatedSide(tickProgress);
        float forward = steering.interpolatedForward(tickProgress);
        return anchorZ - Math.sin(radians) * side + Math.cos(radians) * forward;
    }

    public float getCameraYaw(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING_EMPTY || phase == Phase.LANDING) {
            if (phase == Phase.LANDING_EMPTY) return anchorYaw + 180.0f;
            float impact = IntroConfig.fallShakeEnabled() ? (1.0f - smooth((phaseTicks + tickProgress) / 6.0f)) * LANDING_SHAKE : 0.0f;
            return anchorYaw + 180.0f
                    + (float) Math.sin((phaseTicks + tickProgress) * 1.7f) * impact * 0.16f;
        }
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return lerpAngle(anchorYaw + 180.0f, client.player.getYaw(tickProgress), amount);
        }
        float time = fallTicks + tickProgress;
        float drift = (float) Math.sin(time * 0.065f) * 0.65f;
        float shake = IntroConfig.fallShakeEnabled() ? (float) Math.sin(time * 0.82f) * FALL_SHAKE : 0.0f;
        return anchorYaw + drift + shake;
    }

    public float getCameraPitch(MinecraftClient client, float tickProgress) {
        if (phase == Phase.LANDING_EMPTY) return 19.0f;
        if (phase == Phase.LANDING) {
            float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_TICKS, 0.0f, 1.0f);
            float impact = IntroConfig.fallShakeEnabled() ? (1.0f - smooth((phaseTicks + tickProgress) / 6.0f)) * LANDING_SHAKE : 0.0f;
            float settle = (float) Math.cos((phaseTicks + tickProgress) * 1.55f) * impact * 0.55f;
            return MathHelper.lerp(smooth(t), 19.0f, 8.0f) + settle;
        }
        if (phase == Phase.RETURN_TO_PLAYER && client.player != null) {
            float amount = smooth((phaseTicks + tickProgress) / (float) RETURN_TICKS);
            return MathHelper.lerp(amount, 8.0f, client.player.getPitch(tickProgress));
        }
        float time = fallTicks + tickProgress;
        if (!IntroConfig.fallShakeEnabled()) return 78.0f;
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
    public float getLandingFallRenderOffset(float tickProgress) {
        if (phase != Phase.LANDING) return 0.0f;
        float t = MathHelper.clamp((phaseTicks + tickProgress) / (float) LANDING_FALL_TICKS, 0.0f, 1.0f);
        return 20.0f * (1.0f - t * t);
    }

    private static float blink(float value) {
        float t = MathHelper.clamp(value, 0.0f, 1.0f);
        if (t < 0.35f) return smooth(t / 0.35f);
        if (t < 0.65f) return 1.0f;
        return 1.0f - smooth((t - 0.65f) / 0.35f);
    }
}