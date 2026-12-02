package art.arcane.auram.client.controls;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.Map;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class ControlsExportTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void previewDetectsClearedEntriesAndProtectsNewEdits() throws Exception {
        var path = folder.getRoot().toPath().resolve("auramcontrols.json");
        var key = BindingValue.parse("key.keyboard.a");
        var original = new ControlsProfiles.Profile(Map.of("keep", key, "remove", key, "disable", key), ControlsProfiles.Numpad.AUTO);
        var next = new ControlsProfiles.Profile(Map.of("keep", key, "disable", BindingValue.UNBOUND), ControlsProfiles.Numpad.AUTO);
        ControlsProfiles.save(path, original);
        var preview = ControlsExport.preview(ControlsExport.Mode.PLAYER, next, path);
        assertEquals(2, preview.changes().size());
        assertNull(preview.changes().get(1).after());
        assertEquals(BindingValue.UNBOUND, preview.changes().get(0).after());
        assertTrue(preview.stillCurrent(next, path));
        assertFalse(preview.stillCurrent(original, path));
        Files.writeString(path, "{}\n");
        assertFalse(preview.stillCurrent(next, path));
    }
}
