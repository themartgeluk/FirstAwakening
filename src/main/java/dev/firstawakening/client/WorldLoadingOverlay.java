package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Replaces the visible vanilla world-entry progress screen with the branded overlay. */
public final class WorldLoadingOverlay {
    private static final Identifier SPINNER =
            Identifier.of(FirstAwakeningClient.MOD_ID, "textures/gui/grass_block_spinner.png");

    private WorldLoadingOverlay() {}

    public static void register() {
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof LevelLoadingScreen)) return;
            if (!IntroConfig.introEnabled() || SeenWorldStore.hasSeen(client)) return;
            ScreenEvents.afterRender(screen).register((renderedScreen, context, mouseX, mouseY, tickDelta) ->
                    render(context, client));
        });
    }

    private static void render(DrawContext context, MinecraftClient client) {
        int width = context.getScaledWindowWidth();
        int height = context.getScaledWindowHeight();
        int centerX = width / 2;
        int centerY = height / 2;
        float rotation = (System.currentTimeMillis() % 6000L) * (float) (Math.PI * 2.0 / 6000.0);
        int iconSize = Math.min(64, Math.max(42, height / 10));

        // Draw after vanilla's world-generation screen so the custom UI is truly on top.
        context.fill(0, 0, width, height, 0xFF08090C);
        var matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(centerX, centerY - 44);
        matrices.rotate(rotation);
        matrices.translate(-iconSize / 2.0f, -iconSize / 2.0f);
        context.drawTexture(RenderPipelines.GUI_TEXTURED, SPINNER, 0, 0,
                0.0f, 0.0f, iconSize, iconSize, 128, 128);
        matrices.popMatrix();

        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("FIRST AWAKENING"), centerX, centerY + 2, 0xFFF4F4F4);
        context.drawCenteredTextWithShadow(client.textRenderer,
                Text.literal("Preparing your world"), centerX, centerY + 23, 0xFF9A9DA5);

        int barWidth = Math.min(220, Math.max(112, width / 3));
        int left = centerX - barWidth / 2;
        int top = centerY + 49;
        context.fill(left, top, left + barWidth, top + 3, 0xFF292B30);
        int animatedWidth = Math.max(24, Math.round(barWidth * 0.28f));
        int travel = Math.max(1, barWidth - animatedWidth);
        int offset = (int) ((System.currentTimeMillis() / 8L) % (travel * 2L));
        if (offset > travel) offset = travel * 2 - offset;
        context.fill(left + offset, top, left + offset + animatedWidth, top + 3, 0xFFEDEFF2);
    }
}
