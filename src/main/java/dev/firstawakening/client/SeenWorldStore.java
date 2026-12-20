package dev.firstawakening.client;

import dev.firstawakening.FirstAwakeningClient;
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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Persists completed intros without writing readable server addresses or local save paths.
 * A per-install random salt makes casual matching harder; this is not encryption against someone
 * who can read both the history file and its local salt file.
 */
final class SeenWorldStore {
    private static final Path DIRECTORY = FabricLoader.getInstance().getConfigDir().resolve("firstawakening");
    private static final Path FILE = DIRECTORY.resolve("seen-worlds.txt");
    private static final Path SALT_FILE = DIRECTORY.resolve("history.salt");
    private static final String WORLD_ID_FILE = "firstawakening-world-id.txt";
    private static final Set<String> SEEN = new HashSet<>();
    private static boolean loaded;
    private static byte[] salt;

    private SeenWorldStore() {}

    static boolean hasSeen(MinecraftClient client) {
        String key = worldKey(client);
        if (key == null) return false;
        load();
        return SEEN.contains(stableId(key)) || legacyWorldKey(client)
                .map(SeenWorldStore::legacyId).map(SEEN::contains).orElse(false);
    }

    static void markSeen(MinecraftClient client) {
        String key = worldKey(client);
        if (key == null) return;
        load();
        String id = stableId(key);
        if (!SEEN.add(id)) return;
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, id + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not save First Awakening world history.", exception);
        }
    }

    private static String worldKey(MinecraftClient client) {
        IntegratedServer integratedServer = client.getServer();
        if (integratedServer != null) {
            Path root = integratedServer.getSavePath(WorldSavePath.ROOT).toAbsolutePath().normalize();
            return "singleplayer:" + readOrCreateWorldId(root);
        }

        var serverEntry = client.getCurrentServerEntry();
        if (serverEntry != null && serverEntry.address != null && !serverEntry.address.isBlank()) {
            return "multiplayer:" + normalizeAddress(serverEntry.address);
        }
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler != null && handler.getConnection().getAddress() != null) {
            return "multiplayer:" + normalizeAddress(handler.getConnection().getAddress().toString());
        }
        return null;
    }

    private static String readOrCreateWorldId(Path root) {
        Path idFile = root.resolve(WORLD_ID_FILE);
        try {
            if (Files.isRegularFile(idFile)) {
                String value = Files.readString(idFile, StandardCharsets.UTF_8).trim();
                if (!value.isEmpty()) return value;
            }
            String value = UUID.randomUUID().toString();
            Files.writeString(idFile, value, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            return value;
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not store the local world identity; using its folder path.", exception);
            return root.toString();
        }
    }

    private static String normalizeAddress(String address) {
        String normalized = address.trim().toLowerCase(Locale.ROOT);
        if (normalized.endsWith(":25565")) normalized = normalized.substring(0, normalized.length() - 6);
        if (normalized.endsWith(".") && !normalized.endsWith("].")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    /** Old key format is checked once so existing users do not replay completed intros after upgrading. */
    private static java.util.Optional<String> legacyWorldKey(MinecraftClient client) {
        IntegratedServer integratedServer = client.getServer();
        if (integratedServer != null) {
            return java.util.Optional.of("singleplayer:" + integratedServer.getSavePath(WorldSavePath.ROOT)
                    .toAbsolutePath().normalize());
        }
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler != null && handler.getConnection().getAddress() != null) {
            return java.util.Optional.of("multiplayer:" + handler.getConnection().getAddress());
        }
        return java.util.Optional.empty();
    }

    private static String legacyId(String key) {
        return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)).toString();
    }

    private static String stableId(String key) {
        try {
            byte[] keyBytes = key.getBytes(StandardCharsets.UTF_8);
            byte[] input = new byte[salt().length + keyBytes.length];
            System.arraycopy(salt(), 0, input, 0, salt().length);
            System.arraycopy(keyBytes, 0, input, salt().length, keyBytes.length);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", exception);
        }
    }

    private static synchronized byte[] salt() {
        if (salt != null) return salt;
        try {
            Files.createDirectories(DIRECTORY);
            if (Files.isRegularFile(SALT_FILE)) {
                byte[] existing = Files.readAllBytes(SALT_FILE);
                if (existing.length == 32) {
                    salt = existing;
                    return salt;
                }
            }
            salt = new byte[32];
            new SecureRandom().nextBytes(salt);
            Files.write(SALT_FILE, salt, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            return salt;
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not persist the history salt; world history may reset next launch.", exception);
            salt = new byte[32];
            new SecureRandom().nextBytes(salt);
            return salt;
        }
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(FILE)) return;
        try {
            SEEN.addAll(Files.readAllLines(FILE, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            FirstAwakeningClient.LOGGER.warn("Could not read First Awakening world history.", exception);
        }
    }
}
