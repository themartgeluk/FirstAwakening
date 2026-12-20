package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** User-editable client settings, stored in config/firstawakening.properties. */
public final class IntroConfig {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("firstawakening.properties");
    private static boolean loaded;
    private static boolean introEnabled = true;
    private static boolean fallShakeEnabled = true;
    private static float windVolume = 0.82f;

    private IntroConfig() {}

    public static void load() {
        if (loaded) return;
        loaded = true;
        Properties properties = new Properties();
        if (Files.isRegularFile(FILE)) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                properties.load(reader);
                introEnabled = Boolean.parseBoolean(properties.getProperty("intro.enabled", "true"));
                fallShakeEnabled = Boolean.parseBoolean(properties.getProperty("fallShake.enabled", "true"));
                windVolume = parseVolume(properties.getProperty("wind.volume", "0.82"));
            } catch (IOException | IllegalArgumentException exception) {
                FirstAwakeningClient.LOGGER.warn("Could not read First Awakening settings; defaults will be used.", exception);
            }
        } else {
            saveDefaults();
        }
    }

    private static float parseVolume(String value) {
        try {
            return Math.max(0.0f, Math.min(1.0f, Float.parseFloat(value)));
        } catch (NumberFormatException exception) {
            return 0.82f;
        }
    }

    private static void saveDefaults() {
        Properties properties = new Properties();
        properties.setProperty("intro.enabled", "true");
        properties.setProperty("fallShake.enabled", "true");
        properties.setProperty("wind.volume", "0.82");
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                properties.store(writer, "First Awakening client settings. Values are read when Minecraft starts.");
            }
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not create First Awakening settings file.", exception);
        }
    }

    public static boolean introEnabled() { load(); return introEnabled; }
    public static boolean fallShakeEnabled() { load(); return fallShakeEnabled; }
    public static float windVolume() { load(); return windVolume; }
}
