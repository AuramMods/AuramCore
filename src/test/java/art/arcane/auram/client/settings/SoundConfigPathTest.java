package art.arcane.auram.client.settings;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class SoundConfigPathTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void keepsLegacyRulesOnFirstLaunchAndPrefersPackUpdatesAfterward() throws Exception {
        Path config = folder.newFolder("config").toPath();
        Path legacy = Files.createDirectories(config.resolve("dsurround")).resolve("soundconfig.json");
        Files.writeString(legacy, "[{\"soundEventId\":\"minecraft:block.water.ambient\",\"block\":true}]");

        Path active = SoundConfigPath.relocate(config, legacy);
        assertEquals(config.resolve("auram/soundconfig.json"), active);
        assertEquals(Files.readString(legacy), Files.readString(active));

        Files.writeString(active, "[]");
        assertEquals(active, SoundConfigPath.relocate(config, legacy));
        assertEquals("[]", Files.readString(active));
    }

    @Test
    public void providesThePackPathOnFreshInstallsForTheNativeWriter() throws Exception {
        Path config = folder.newFolder("config").toPath();
        Path legacy = config.resolve("dsurround/soundconfig.json");
        Path active = SoundConfigPath.relocate(config, legacy);
        assertFalse(Files.exists(active));
        Files.writeString(active, "[]");
        assertEquals("[]", Files.readString(active));
        assertFalse(Files.exists(legacy));
    }
}
