package dev.firstawakening;

import dev.firstawakening.client.IntroController;
import dev.firstawakening.client.IntroOverlay;
import dev.firstawakening.client.IntroConfig;
import dev.firstawakening.client.WorldLoadingOverlay;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FirstAwakeningClient implements ClientModInitializer {
    public static final String MOD_ID = "firstawakening";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        IntroConfig.load();
        FirstAwakeningSounds.register();
        ClientTickEvents.END_CLIENT_TICK.register(IntroController.getInstance()::tick);
        IntroOverlay.register();
        WorldLoadingOverlay.register();
        LOGGER.info("First Awakening client initialized.");
    }
}