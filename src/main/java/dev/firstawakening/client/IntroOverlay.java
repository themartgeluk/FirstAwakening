package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderPipelines;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/** Draws the custom interstitial, cinematic letterbox, fades, and blinks. */
public final class IntroOverlay {
    private static final Identifier LAYER_ID = Identifier.of(FirstAwakeningClient.MOD_ID, "intro_overlay");
    private static final Identifier SPINNER_TEXTURE =
            Identifier.of(FirstAwakeningClient.MOD_ID, "textures/gui/grass_block_spinner.png");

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

        // The supplied grass-block artwork is the loader's rotating emblem.
        int iconSize = Math.min(58, Math.max(38, height / 11));
        context.getMatrices().push();
        context.getMatrices().translate(centerX, centerY - 43, 0.0f);
        context.getMatrices().multiply(RotationAxis.POSITIVE_Z.rotationDegrees(ticks * 2.4f));
        context.getMatrices().translate(-iconSize / 2.0f, -iconSize / 2.0f, 0.0f);
        context.drawTexture(
                RenderPipelines.GUI_TEXTURED,
                SPINNER_TEXTURE,
                0,
                0,
                0.0f,
                0.0f,
                iconSize,
                iconSize,
                128,
                128
        );
        context.getMatrices().pop();

        context.drawCenteredTextWithShadow(
                client.textRenderer,
                Text.literal("FIRST AWAKENING"),
                centerX,
                centerY + 1,
                0xFFF4F4F4
        );
        context.drawCenteredTextWithShadow(
                client.textRenderer,
                Text.literal("Preparing your world"),
                centerX,
                centerY + 22,
                0xFF9A9DA5
        );

        int barWidth = Math.min(220, Math.max(112, width / 3));
        int left = centerX - barWidth / 2;
        int top = centerY + 48;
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