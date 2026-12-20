package dev.firstawakening.mixin;
import dev.firstawakening.client.IntroController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntityRenderer.class)
public abstract class PlayerFallRenderMixin {
 @Inject(method="render", at=@At("HEAD"))
 private void firstawakening$animateLandingFall(LivingEntity entity,float yaw,float tickProgress,MatrixStack matrices,VertexConsumerProvider vertices,int light,CallbackInfo ci) {
  MinecraftClient client=MinecraftClient.getInstance();
  if(entity==client.player) {
   float offset=IntroController.getInstance().getLandingFallRenderOffset(tickProgress);
   if(offset>0.0f) matrices.translate(0.0,offset,0.0);
  }
 }
}