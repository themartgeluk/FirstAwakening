package dev.firstawakening.mixin;

import dev.firstawakening.client.IntroController;
import dev.firstawakening.client.IntroConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the temporary cinematic camera after vanilla camera positioning. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void firstawakening$applyCinematicCamera(
            World area,
            Entity focusedEntity,
            boolean thirdPerson,
            boolean inverseView,
            float tickProgress,
            CallbackInfo ci
    ) {
        MinecraftClient client = MinecraftClient.getInstance();
        IntroController intro = IntroController.getInstance();
        if (client.player == null || focusedEntity == null) return;

        if (intro.isCameraActive()) {
            Vec3d start = focusedEntity.getCameraPosVec(tickProgress);
            Vec3d desired = new Vec3d(
                    intro.getCameraX(tickProgress),
                    intro.getCameraY(client, tickProgress),
                    intro.getCameraZ(tickProgress)
            );
            // The scripted sky descent is a detached camera; a ray from the grounded
            // player would otherwise clamp it against the underside of terrain.
            if (intro.getPhase() == IntroController.Phase.DARKEN
                    || intro.getPhase() == IntroController.Phase.LOADING
                    || intro.getPhase() == IntroController.Phase.REVEAL
                    || intro.getPhase() == IntroController.Phase.EYES_OPEN
                    || intro.getPhase() == IntroController.Phase.FIRST_BLINK
                    || intro.getPhase() == IntroController.Phase.BETWEEN_BLINKS
                    || intro.getPhase() == IntroController.Phase.SECOND_BLINK
                    || intro.getPhase() == IntroController.Phase.FALLING) {
                this.setPos(desired.x, desired.y, desired.z);
                this.setRotation(intro.getCameraYaw(client, tickProgress), intro.getCameraPitch(client, tickProgress));
                return;
            }
            var hit = area.raycast(new RaycastContext(
                    start, desired,
                    RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE,
                    focusedEntity
            ));
            if (hit.getType() == HitResult.Type.BLOCK) {
                Vec3d direction = desired.subtract(start).normalize();
                Vec3d clamped = hit.getPos().subtract(direction.multiply(0.18));
                this.setPos(clamped.x, clamped.y, clamped.z);
            } else {
                this.setPos(desired.x, desired.y, desired.z);
            }
            this.setRotation(
                    intro.getCameraYaw(client, tickProgress),
                    intro.getCameraPitch(client, tickProgress)
            );
            return;
        }

        // A separate, restrained first-person shake for ordinary gameplay falls.
        if (!IntroConfig.fallShakeEnabled() || client.options.getPerspective() != Perspective.FIRST_PERSON) return;
        double downwardSpeed = -client.player.getVelocity().y;
        float distance = (float) client.player.fallDistance;
        if (distance < 2.0f || downwardSpeed < 0.12) return;

        float intensity = MathHelper.clamp((distance - 2.0f) / 14.0f, 0.0f, 1.0f)
                * MathHelper.clamp((float) (downwardSpeed / 1.35), 0.0f, 1.0f);
        if (intensity <= 0.0f) return;
        float time = client.player.age + tickProgress;
        float yawShake = (float) Math.sin(time * 0.73f) * 0.38f * intensity;
        float pitchShake = (float) Math.cos(time * 0.91f) * 0.52f * intensity;
        this.setRotation(client.player.getYaw(tickProgress) + yawShake,
                client.player.getPitch(tickProgress) + pitchShake);
    }
}
