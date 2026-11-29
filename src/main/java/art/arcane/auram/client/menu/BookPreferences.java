package art.arcane.auram.client.menu;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

final class BookPreferences {
    static final int DOCK_SIZE = 9;
    private static final int HISTORY_LIMIT = 256;
    private static final Gson GSON = new Gson();
    private static final Logger LOGGER = LogUtils.getLogger();

    private final Path file;
    private final String[] dock = new String[DOCK_SIZE];
    private final List<String> recent = new ArrayList<>();

    BookPreferences(Path file) {
        this.file = file;
        if (!Files.isRegularFile(file)) return;
        try (var reader = Files.newBufferedReader(file)) {
            Data data = GSON.fromJson(reader, Data.class);
            if (data == null) return;
            if (data.dock() != null) System.arraycopy(data.dock(), 0, dock, 0, Math.min(data.dock().length, dock.length));
            if (data.recent() != null) {
                new LinkedHashSet<>(data.recent()).stream().filter(Objects::nonNull).limit(HISTORY_LIMIT).forEach(recent::add);
            }
        } catch (IOException | JsonParseException error) {
            LOGGER.warn("Could not read Auram's Books preferences", error);
        }
    }

    List<String> recent() {
        return List.copyOf(recent);
    }

    String lastOpened() {
        return recent.isEmpty() ? null : recent.get(0);
    }

    String pinned(int slot) {
        return dock[slot];
    }

    void opened(String key) {
        recent.remove(key);
        recent.add(0, key);
        if (recent.size() > HISTORY_LIMIT) recent.remove(recent.size() - 1);
        save();
    }

    void replace(String previous, String updated) {
        if (previous.equals(updated)) return;
        int slot = Arrays.asList(dock).indexOf(previous);
        if (slot >= 0) {
            int existing = Arrays.asList(dock).indexOf(updated);
            if (existing >= 0) dock[existing] = null;
            dock[slot] = updated;
        }
        recent.remove(previous);
    }

    void pin(int to, String book) {
        if (book.equals(dock[to])) return;
        int from = Arrays.asList(dock).indexOf(book);
        if (from >= 0) dock[from] = dock[to];
        dock[to] = book;
        save();
    }

    void unpin(int slot) {
        if (dock[slot] == null) return;
        dock[slot] = null;
        save();
    }

    private void save() {
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var writer = Files.newBufferedWriter(temporary)) {
                GSON.toJson(new Data(dock, recent), writer);
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            LOGGER.warn("Could not save Auram's Books preferences", error);
        }
    }

    private record Data(String[] dock, List<String> recent) {}
}
