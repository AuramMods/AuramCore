package art.arcane.auram.internal.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

public class RecipeCache {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FMLPaths.CONFIGDIR.get().resolve("auram");
    private static final Path CACHE_FILE = CONFIG_DIR.resolve("rock_recipes.json");
    private static final Path INPUT_FILE = CONFIG_DIR.resolve("rock-recipes-fingerprint.v1.txt");
    public static final Map<String, CachedRecipe> RECIPE_MAP = new HashMap<>();

    public static void load() {
        try (var reader = Files.newBufferedReader(CACHE_FILE)) {
            var type = new TypeToken<Map<String, CachedRecipe>>() {}.getType();
            Map<String, CachedRecipe> loaded = GSON.fromJson(reader, type);
            if (loaded != null) {
                RECIPE_MAP.putAll(loaded);
                LOGGER.info("Loaded {} cached rock recipes", RECIPE_MAP.size());
            }
        } catch (NoSuchFileException ignored) {
            // No previous mappings on a fresh installation.
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not read cached rock recipes", e);
        }
    }

    public static boolean matches(String fingerprint) {
        if (fingerprint == null || RECIPE_MAP.isEmpty()) return false;
        try {
            return metadata(fingerprint, RECIPE_MAP).equals(Files.readString(INPUT_FILE));
        } catch (NoSuchFileException ignored) {
            return false;
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("Could not read cached rock recipe fingerprint", e);
            return false;
        }
    }

    public static void save(Map<ResourceLocation, CachedRecipe> newMappings, String fingerprint) {
        Map<String, CachedRecipe> stringMap = new TreeMap<>();
        newMappings.forEach((key, recipe) -> stringMap.put(key.toString(), recipe));
        try {
            if (!stringMap.equals(RECIPE_MAP) || !Files.exists(CACHE_FILE)) {
                replace(CACHE_FILE, GSON.toJson(stringMap));
                LOGGER.info("Updated rock recipe cache file");
            }
            if (fingerprint == null) {
                Files.deleteIfExists(INPUT_FILE);
            } else {
                replace(INPUT_FILE, metadata(fingerprint, stringMap));
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not store rock recipe cache", e);
        }
    }

    private static String metadata(String fingerprint, Map<String, CachedRecipe> recipes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            new TreeMap<>(recipes).forEach((key, value) -> {
                digest.update((key + "\0" + Objects.toString(value.drop) + "\0" + value.count + "\n")
                        .getBytes(StandardCharsets.UTF_8));
            });
            return fingerprint + "\n" + HexFormat.of().formatHex(digest.digest()) + "\n";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void replace(Path path, String contents) throws IOException {
        Files.createDirectories(CONFIG_DIR);
        Path temp = Files.createTempFile(CONFIG_DIR, path.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temp, contents);
            try {
                Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
