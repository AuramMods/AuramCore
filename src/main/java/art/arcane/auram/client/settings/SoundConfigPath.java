package art.arcane.auram.client.settings;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class SoundConfigPath {
    private SoundConfigPath() {}

    public static Path relocate(Path configDirectory, Path legacy) throws IOException {
        Path target = configDirectory.resolve("auram").resolve("soundconfig.json");
        Files.createDirectories(target.getParent());
        if (Files.notExists(target) && Files.exists(legacy)) {
            try {
                Files.copy(legacy, target);
            } catch (FileAlreadyExistsException ignored) {
                // The pack installed its own sound config during migration.
            }
        }
        return target;
    }
}
