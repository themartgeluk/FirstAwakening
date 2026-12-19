package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Draws the initial fade, a minimal interstitial, and the eye-blink effects. */
public final class IntroOverlay {
    private static final Identifier LAYER_ID = Identifier.of(FirstAwakeningClient.MOD_ID, "intro_overlay");

    private IntroOverlay() {}

    public static void register() {
        HudElementRegistry.addLast(LAYER_ID, IntroOverlay::render);
    }

    private static void render(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        IntroController controller = IntroController.getInstance();
        IntroController.Phase phase = controller.getPhase();
        if (phase == IntroController.Phase.IDLE || phase == IntroController.Phase.COMPLETE) return;

        MinecraftClient client = MinecraftClient.getInstance();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        float alpha = controller.getOverlayAlpha();

        if (alpha > 0.001f) {
            int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
            context.fill(0, 0, width, height, alphaByte << 24);
        }

        if (phase == IntroController.Phase.LOADING) {
            int centerX = width / 2;
            int centerY = height / 2;
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("FIRST AWAKENING"), centerX, centerY - 18, 0xFFFFFFFF);
            context.drawCenteredTextWithShadow(client.textRenderer, Text.literal("Preparing your world"), centerX, centerY + 2, 0xFF9B9B9B);

            int barWidth = Math.min(180, Math.max(100, width / 3));
            int left = centerX - barWidth / 2;
            int top = centerY + 20;
            context.fill(left, top, left + barWidth, top + 2, 0xFF343434);
            int progressWidth = Math.round(barWidth * controller.getLoadingProgress());
            if (progressWidth > 0) context.fill(left, top, left + progressWidth, top + 2, 0xFFE7E7E7);
        }
    }
}
