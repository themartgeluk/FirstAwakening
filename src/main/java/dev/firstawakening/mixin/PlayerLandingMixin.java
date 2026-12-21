package dev.firstawakening.mixin;

import dev.firstawakening.client.IntroController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Offset only the local player's rendered model, never its physical position. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerLandingMixin {
    @Inject(method = "getPositionOffset(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)Lnet/minecraft/util/math/Vec3d;", at = @At("RETURN"), cancellable = true)
    private void firstawakening$landingOffset(PlayerEntityRenderState state, CallbackInfoReturnable<Vec3d> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || state.id != client.player.getId()) return;
        float offset = IntroController.getInstance().getLandingFallRenderOffset(0.0f);
        if (offset > 0.0f) cir.setReturnValue(cir.getReturnValue().add(0.0, offset, 0.0));
    }
}
