package art.arcane.auram.client.controls;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ControlsProfilesTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void oldAuramProfileKeepsAll407KeysWithoutMakingThemPersonalOverrides() throws Exception {
        String text;
        try (var fixture = getClass().getResourceAsStream("auram-controls-13be3607.txt")) {
            text = new String(fixture.readAllBytes(), StandardCharsets.UTF_8);
        }
        var legacy = ControlsProfiles.legacy(text);
        assertEquals(407, legacy.size());
        var layers = new ControlLayers();
        legacy.keySet().forEach(id -> layers.register(id, BindingValue.UNBOUND));
        var defaults = new LinkedHashMap<>(legacy);
        var arrows = Map.of("forward", "up", "backward", "down", "left", "left", "right", "right", "up", "page.up", "down", "page.down");
        var modernFile = new LinkedHashMap<>(legacy);
        arrows.forEach((direction, name) -> {
            String id = "key.imperium.selection." + direction;
            var base = BindingValue.parse("key.keyboard." + name);
            layers.register(id, base);
            defaults.put(id, BindingValue.UNBOUND);
            modernFile.put(id, base);
        });
        layers.replaceAuram(defaults);
        layers.importLegacy(modernFile);
        assertTrue(layers.player().isEmpty());
        assertEquals(defaults, layers.effective());
        assertEquals(BindingValue.parse("key.keyboard.keypad.subtract"), layers.resolve("iris.keybind.reload").value());
        assertEquals(BindingValue.parse("key.keyboard.k"), layers.resolve("key.adapt.open_skills").value());
    }

    @Test
    public void migrationPreservesMouseModifiersDeliberateUnbindsAndMissingModsAcrossUpdates() throws Exception {
        var path = folder.getRoot().toPath().resolve("playercontrols.json");
        var base = BindingValue.parse("key.keyboard.a");
        var custom = BindingValue.parse("key.mouse.4:CONTROL");
        var layers = new ControlLayers();
        layers.register("changed", base);
        layers.register("disabled", base);
        layers.register("fresh", base);
        layers.importLegacy(Map.of("changed", custom, "disabled", BindingValue.UNBOUND, "gone", custom));
        ControlsProfiles.save(path, new ControlsProfiles.Profile(layers.player(), ControlsProfiles.Numpad.SHOW));
        String saved = Files.readString(path);
        var persisted = ControlsProfiles.load(path).profile();
        layers.replaceAuram(Map.of("fresh", custom, "changed", BindingValue.UNBOUND));
        layers.replacePlayer(persisted.bindings());
        assertEquals(ControlsProfiles.Numpad.SHOW, persisted.numpad());
        assertEquals(custom, layers.resolve("changed").value());
        assertEquals(custom, layers.resolve("fresh").value());
        assertEquals(BindingValue.UNBOUND, layers.resolve("disabled").value());
        assertEquals(custom, layers.player().get("gone"));
        assertEquals(saved, Files.readString(path));
        layers.editPlayer("disabled", BindingValue.UNBOUND);
        assertEquals(base, layers.resolve("disabled").value());
    }

    @Test
    public void corruptedFileUsesLastValidBackupAndPreservesBrokenContents() throws Exception {
        var path = folder.getRoot().toPath().resolve("playercontrols.json");
        var old = new ControlsProfiles.Profile(Map.of("first", BindingValue.UNBOUND), ControlsProfiles.Numpad.AUTO);
        ControlsProfiles.save(path, old);
        Files.writeString(path, "{broken");
        Files.writeString(path.resolveSibling("playercontrols.json.tmp-test.json"), "{unfinished");
        assertEquals(old, ControlsProfiles.load(path).profile());
        ControlsProfiles.save(path, ControlsProfiles.EMPTY);
        assertEquals("{broken", Files.readString(path.resolveSibling("playercontrols.json.invalid")));
        assertEquals(old, ControlsProfiles.decode(Files.readString(ControlsProfiles.backup(path))));
    }
}
