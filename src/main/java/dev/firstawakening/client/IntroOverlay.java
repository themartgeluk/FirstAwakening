package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Draws the custom interstitial, cinematic letterbox, fades, and blinks. */
public final class IntroOverlay {
    private static final Identifier LAYER_ID = Identifier.of(FirstAwakeningClient.MOD_ID, "intro_overlay");

    private IntroOverlay() {}

    public static void register() {
        HudElementRegistry.addLast(LAYER_ID, IntroOverlay::render);
    }

    private static void render(DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounter) {
        IntroController controller = IntroController.getInstance();
        IntroController.Phase phase = controller.getPhase();
        if (phase == IntroController.Phase.IDLE || phase == IntroController.Phase.COMPLETE) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        float alpha = controller.getOverlayAlpha();

        if (alpha > 0.001f) {
            int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
            context.fill(0, 0, width, height, alphaByte << 24);
        }

        if (phase == IntroController.Phase.LOADING) {
            renderLoader(context, client, controller, width, height);
        } else if (isCinematicPhase(phase)) {
            int barHeight = Math.max(8, Math.round(height * 0.065f));
            context.fill(0, 0, width, barHeight, 0xC9000000);
            context.fill(0, height - barHeight, width, height, 0xC9000000);
        }
    }

    private static void renderLoader(
            DrawContext context,
            MinecraftClient client,
            IntroController controller,
            int width,
            int height
    ) {
        int centerX = width / 2;
        int centerY = height / 2 - 8;
        int ticks = controller.getPhaseTicks();

        // Twelve softly rotating marks form a restrained loading glyph.
        for (int i = 0; i < 12; i++) {
            double angle = (i * Math.PI * 2.0 / 12.0) + ticks * 0.075;
            int x = centerX + (int) Math.round(Math.cos(angle) * 17.0);
            int y = centerY - 38 + (int) Math.round(Math.sin(angle) * 17.0);
            int distance = Math.floorMod(i - ticks / 4, 12);
            int shade = 110 + (11 - distance) * 13;
            int color = (Math.min(255, shade) << 24) | 0x00FFFFFF;
            context.fill(x - 1, y - 3, x + 2, y + 4, color);
        }

        context.drawCenteredTextWithShadow(
                client.textRenderer,
                Text.literal("FIRST AWAKENING"),
                centerX,
                centerY - 4,
                0xFFF4F4F4
        );
        context.drawCenteredTextWithShadow(
                client.textRenderer,
                Text.literal("Preparing your world"),
                centerX,
                centerY + 17,
                0xFF9A9DA5
        );

        int barWidth = Math.min(220, Math.max(112, width / 3));
        int left = centerX - barWidth / 2;
        int top = centerY + 43;
        context.fill(left, top, left + barWidth, top + 3, 0xFF292B30);
        int progressWidth = Math.round(barWidth * controller.getLoadingProgress());
        if (progressWidth > 0) {
            context.fill(left, top, left + progressWidth, top + 3, 0xFFEDEFF2);
        }

        int percentage = Math.round(controller.getLoadingProgress() * 100.0f);
        context.drawCenteredTextWithShadow(
                client.textRenderer,
                Text.literal(percentage + "%"),
                centerX,
                top + 12,
                0xFF777C86
        );
    }

    private static boolean isCinematicPhase(IntroController.Phase phase) {
        return phase == IntroController.Phase.EYES_OPEN
                || phase == IntroController.Phase.FIRST_BLINK
                || phase == IntroController.Phase.BETWEEN_BLINKS
                || phase == IntroController.Phase.SECOND_BLINK
                || phase == IntroController.Phase.FALLING
                || phase == IntroController.Phase.LANDING
                || phase == IntroController.Phase.RETURN_TO_PLAYER;
    }
}
