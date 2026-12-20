package dev.firstawakening.mixin;

import dev.firstawakening.client.IntroController;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Prevents ordinary movement while the camera-only intro is playing. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void firstawakening$lockPlayerMovement(CallbackInfo ci) {
        if (IntroController.getInstance().isMovementLocked()) {
            KeyboardInput input = (KeyboardInput) (Object) this;
            input.playerInput = new PlayerInput(false, false, false, false, false, false, false);
        }
    }
}
