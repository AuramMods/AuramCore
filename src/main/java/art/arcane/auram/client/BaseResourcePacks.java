package art.arcane.auram.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public final class BaseResourcePacks {
    private static final Logger LOGGER = LogUtils.getLogger();

    private BaseResourcePacks() {}

    public static List<PackResources> insert(Path gameDirectory, List<PackResources> selected) {
        Path directory = gameDirectory.resolve("oresourcepacks");
        Path config = directory.resolve("packs.json");
        var available = new HashMap<String, Pack.ResourcesSupplier>();
        JsonArray enabled;
        try (var reader = Files.newBufferedReader(config)) {
            enabled = GsonHelper.getAsJsonArray(GsonHelper.parse(reader), "enabled");
            if (enabled.isEmpty()) return selected;
            FolderRepositorySource.discoverPacks(directory, false, (path, supplier) -> {
                if (!Files.isSymbolicLink(path)) available.put(path.getFileName().toString(), supplier);
            });
        } catch (NoSuchFileException missing) {
            return selected;
        } catch (IOException | JsonParseException error) {
            LOGGER.warn("Cannot read base resource packs from {}", config, error);
            return selected;
        }

        var packs = new ArrayList<>(selected);
        int index = basePosition(selected);
        for (var entry : enabled) {
            if (!GsonHelper.isStringValue(entry)) {
                LOGGER.warn("Expected a pack filename in {}, ignoring {}", config, entry);
                continue;
            }
            String name = entry.getAsString();
            var supplier = available.remove(name);
            if (supplier == null) {
                LOGGER.warn("Missing, invalid or duplicate base resource pack {} in {}", name, config);
                continue;
            }
            String id = "oresourcepacks/" + name;
            if (Pack.readPackInfo(id, supplier) != null) packs.add(index++, supplier.open(id));
        }
        return packs;
    }

    private static int basePosition(List<PackResources> selected) {
        int position = 0;
        for (int index = 0; index < selected.size(); index++) {
            String id = selected.get(index).packId();
            if (id.startsWith("file/")) break;
            if (id.equals("vanilla") || id.equals("mod_resources")) position = index + 1;
        }
        return position;
    }
}
