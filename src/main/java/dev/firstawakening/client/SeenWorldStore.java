package dev.firstawakening.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Persists completed intros per local save or remote server address. */
final class SeenWorldStore {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("firstawakening/seen-worlds.txt");
    private static final Set<String> SEEN = new HashSet<>();
    private static boolean loaded;

    private SeenWorldStore() {}

    static boolean hasSeen(MinecraftClient client) {
        String key = worldKey(client);
        if (key == null) {
            return false;
        }
        load();
        return SEEN.contains(stableId(key));
    }

    static void markSeen(MinecraftClient client) {
        String key = worldKey(client);
        if (key == null) {
            return;
        }

        load();
        String id = stableId(key);
        if (!SEEN.add(id)) {
            return;
        }

        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(
                    FILE,
                    id + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not save First Awakening world history.", exception);
        }
    }

    private static String worldKey(MinecraftClient client) {
        IntegratedServer integratedServer = client.getServer();
        if (integratedServer != null) {
            return "singleplayer:" + integratedServer.getSavePath(WorldSavePath.ROOT)
                    .toAbsolutePath().normalize();
        }

        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler != null && handler.getConnection().getAddress() != null) {
            return "multiplayer:" + handler.getConnection().getAddress();
        }

        return null;
    }

    private static String stableId(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;

        if (!Files.isRegularFile(FILE)) {
            return;
        }

        try {
            SEEN.addAll(Files.readAllLines(FILE, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not read First Awakening world history.", exception);
        }
    }
}
