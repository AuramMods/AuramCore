package art.arcane.auram.client.controls;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

record ControlsExport(Mode mode, ControlsProfiles.Profile profile, String destinationContents, List<Change> changes) {
    enum Mode { PLAYER, EFFECTIVE }

    record Change(String id, BindingValue before, BindingValue after) {}

    static ControlsExport preview(Mode mode, ControlsProfiles.Profile source, Path path) throws IOException {
        String contents = currentContents(path);
        var prior = ControlsProfiles.load(path).profile().bindings();
        return new ControlsExport(mode, source, contents, changes(prior, source.bindings()));
    }

    boolean stillCurrent(ControlsProfiles.Profile source, Path path) throws IOException {
        return profile.equals(source) && Objects.equals(destinationContents, currentContents(path));
    }

    private static String currentContents(Path path) throws IOException {
        return Files.exists(path) ? Files.readString(path) : null;
    }

    static List<Change> changes(Map<String, BindingValue> previous, Map<String, BindingValue> next) {
        var keys = new TreeSet<>(previous.keySet());
        keys.addAll(next.keySet());
        var changes = new ArrayList<Change>();
        for (String id : keys) {
            var before = previous.get(id);
            var after = next.get(id);
            if (!Objects.equals(before, after)) changes.add(new Change(id, before, after));
        }
        return List.copyOf(changes);
    }
}
