package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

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
        if (phase == IntroController.Phase.IDLE || phase == IntroController.Phase.COMPLETE) return;

        MinecraftClient client = MinecraftClient.getInstance();
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        float tickProgress = tickCounter.getTickProgress(false);
        float alpha = controller.getOverlayAlpha(tickProgress);

        if (alpha > 0.001f) {
            int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
            context.fill(0, 0, width, height, alphaByte << 24);
        }

        float eyelid = controller.getEyelidClosure(tickProgress);
        if (eyelid > 0.001f) renderEyelids(context, width, height, eyelid);

        if (phase == IntroController.Phase.LOADING) {
            // The branded loader is drawn over LevelLoadingScreen before the world appears.
            // Once the world exists, keep this short wind-only interval fully black.
        } else if (isCinematicPhase(phase)) {
            context.drawCenteredTextWithShadow(
                    client.textRenderer,
                    Text.literal(controller.getSkipProgress() > 0.0f
                            ? "Hold SPACE to skip  " + Math.round(controller.getSkipProgress() * 100) + "%"
                            : "Hold SPACE to skip  •  WASD to steer"),
                    width / 2, height - Math.max(34, height / 12), 0xBFFFFFFF
            );
            int barHeight = Math.max(8, Math.round(height * 0.065f));
            context.fill(0, 0, width, barHeight, 0xC9000000);
            context.fill(0, height - barHeight, width, height, 0xC9000000);
        }
    }

    /** Draw opaque lids with a curved opening. At zero closure the whole
     * viewport is visible; at full closure it is completely covered. */
    private static void renderEyelids(DrawContext context, int width, int height, float closure) {
        float amount = Math.max(0.0f, Math.min(1.0f, closure));
        if (amount <= 0.0f) return;
        if (amount >= 0.999f) {
            context.fill(0, 0, width, height, 0xFF000000);
            return;
        }
        // Curvature vanishes as the lids open, so the final frame has no border.
        // The upper lid travels farther than the lower one.
        int step = 4;
        float center = height * 0.53f;
        for (int x = 0; x < width; x += step) {
            float nx = (2.0f * (x + step * 0.5f) / width) - 1.0f;
            float edge = Math.min(1.0f, nx * nx);
            float top = amount * (center + height * 0.10f * edge * (1.0f - amount));
            float bottom = amount * (height - center + height * 0.10f * edge * (1.0f - amount));
            int right = Math.min(width, x + step);
            int upper = Math.max(0, Math.min(height, Math.round(top)));
            int lower = Math.max(upper, Math.min(height, height - Math.round(bottom)));
            context.fill(x, 0, right, upper, 0xFF000000);
            context.fill(x, lower, right, height, 0xFF000000);
        }
    }

    private static void renderLoader(
            DrawContext context,
            MinecraftClient client,
            IntroController controller,
            int width,
            int height,
            float tickProgress
    ) {
        int centerX = width / 2;
        int centerY = height / 2 - 8;
        float ticks = controller.getPhaseTicks() + tickProgress;
        int iconSize = Math.min(58, Math.max(38, height / 11));

        // Matrix3x2fStack uses 2D matrix operations (pushMatrix/popMatrix and radians).
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX, centerY - 43);
        matrices.rotate((float) Math.toRadians(ticks * 2.4));
        matrices.translate(-iconSize / 2.0f, -iconSize / 2.0f);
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
        matrices.popMatrix();

        context.drawCenteredTextWithShadow(
                client.textRenderer, Text.literal("Hold SPACE to skip"),
                centerX, topSafeY(height), 0xFFB8BBC2
        );
        context.drawCenteredTextWithShadow(
                client.textRenderer, Text.literal("FIRST AWAKENING"),
                centerX, centerY + 1, 0xFFF4F4F4
        );
        context.drawCenteredTextWithShadow(
                client.textRenderer, Text.literal("Preparing your world"),
                centerX, centerY + 22, 0xFF9A9DA5
        );

        int barWidth = Math.min(220, Math.max(112, width / 3));
        int left = centerX - barWidth / 2;
        int top = centerY + 48;
        context.fill(left, top, left + barWidth, top + 3, 0xFF292B30);
        int progressWidth = Math.round(barWidth * controller.getLoadingProgress(tickProgress));
        if (progressWidth > 0) context.fill(left, top, left + progressWidth, top + 3, 0xFFEDEFF2);

        int percentage = Math.round(controller.getLoadingProgress(tickProgress) * 100.0f);
        context.drawCenteredTextWithShadow(
                client.textRenderer, Text.literal(percentage + "%"),
                centerX, top + 12, 0xFF777C86
        );
    }

    private static int topSafeY(int height) { return height - Math.max(28, height / 14); }

    private static boolean isCinematicPhase(IntroController.Phase phase) {
        return phase == IntroController.Phase.EYES_OPEN
                || phase == IntroController.Phase.LANDING_EMPTY
                || phase == IntroController.Phase.FIRST_BLINK
                || phase == IntroController.Phase.BETWEEN_BLINKS
                || phase == IntroController.Phase.SECOND_BLINK
                || phase == IntroController.Phase.FALLING
                || phase == IntroController.Phase.LANDING
                || phase == IntroController.Phase.RETURN_TO_PLAYER;
    }
}