package art.arcane.auram.client.controls;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

final class ControlsProfiles {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int VERSION = 1;
    static final Profile EMPTY = new Profile(Map.of(), Numpad.AUTO);

    enum Numpad { AUTO, SHOW, HIDE }

    record Profile(Map<String, BindingValue> bindings, Numpad numpad) {
        Profile {
            bindings = Map.copyOf(bindings);
        }
    }

    record Read(Profile profile, boolean existed) {}

    private ControlsProfiles() {}

    static Read load(Path path) {
        var backup = backup(path);
        for (var candidate : new Path[] {path, backup}) {
            if (!Files.exists(candidate)) continue;
            try {
                return new Read(decode(Files.readString(candidate)), true);
            } catch (IOException | RuntimeException ex) {
                LOGGER.warn("Could not read controls profile {}", candidate, ex);
            }
        }
        return new Read(EMPTY, Files.exists(path) || Files.exists(backup));
    }

    static Profile decode(String text) {
        var root = JsonParser.parseString(text).getAsJsonObject();
        var version = root.getAsJsonPrimitive("version");
        if (version == null || !version.isNumber() || !Integer.toString(VERSION).equals(version.getAsString())) {
            throw new IllegalArgumentException("Unsupported controls profile version");
        }
        var values = new LinkedHashMap<String, BindingValue>();
        for (var entry : root.getAsJsonObject("bindings").entrySet()) {
            if (entry.getKey().isBlank() || !entry.getValue().getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Invalid binding entry " + entry.getKey());
            }
            values.put(entry.getKey(), BindingValue.parse(entry.getValue().getAsString()));
        }
        var numpad = root.has("numpad") ? Numpad.valueOf(root.get("numpad").getAsString()) : Numpad.AUTO;
        return new Profile(values, numpad);
    }

    static String encode(Profile profile) {
        var root = new JsonObject();
        root.addProperty("version", VERSION);
        var map = new JsonObject();
        for (var entry : new TreeMap<>(profile.bindings()).entrySet()) {
            map.addProperty(entry.getKey(), entry.getValue().encode());
        }
        root.add("bindings", map);
        if (profile.numpad() != Numpad.AUTO) root.addProperty("numpad", profile.numpad().name());
        return GSON.toJson(root) + "\n";
    }

    static void save(Path path, Profile profile) throws IOException {
        var backup = backup(path);
        if (Files.exists(path)) {
            String existing = Files.readString(path);
            try {
                decode(existing);
                writeAtomic(backup, existing);
            } catch (RuntimeException invalid) {
                // Leave the last valid backup available and preserve the failed edit for manual recovery.
                writeAtomic(path.resolveSibling(path.getFileName() + ".invalid"), existing);
            }
        } else if (!Files.exists(backup)) {
            writeAtomic(backup, encode(profile));
        }
        writeAtomic(path, encode(profile));
    }

    static void writeAtomic(Path path, String text) throws IOException {
        Files.createDirectories(path.getParent());
        var pending = Files.createTempFile(path.getParent(), path.getFileName() + ".tmp-", ".json");
        try {
            Files.writeString(pending, text);
            try {
                Files.move(pending, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(pending, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    static Map<String, BindingValue> legacy(Path path) {
        if (!Files.exists(path)) return Map.of();
        try {
            return legacy(Files.readString(path));
        } catch (IOException ex) {
            LOGGER.warn("Could not read the legacy controls in {}", path, ex);
            return Map.of();
        }
    }

    static Map<String, BindingValue> legacy(String options) {
        var result = new LinkedHashMap<String, BindingValue>();
        for (var line : options.split("\\R")) {
            int colon = line.indexOf(':');
            if (!line.startsWith("key_") || colon <= 4) continue;
            try {
                result.put(line.substring(4, colon), BindingValue.parse(line.substring(colon + 1)));
            } catch (IllegalArgumentException ex) {
                LOGGER.warn("Skipping malformed legacy binding {}", line.substring(4, colon));
            }
        }
        return result;
    }

    static Path backup(Path path) {
        return path.resolveSibling(path.getFileName() + ".backup");
    }
}
