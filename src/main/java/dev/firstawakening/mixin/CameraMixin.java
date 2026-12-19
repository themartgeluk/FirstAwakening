package dev.firstawakening.mixin;

import dev.firstawakening.client.IntroController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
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
        if (!intro.isCameraActive() || client.player == null) {
            return;
        }

        this.setPos(intro.getCameraX(), intro.getCameraY(tickProgress), intro.getCameraZ());
        this.setRotation(
                intro.getCameraYaw(client, tickProgress),
                intro.getCameraPitch(client, tickProgress)
        );
    }
}
