package art.arcane.auram.client.jei;

import net.minecraftforge.fml.loading.FMLPaths;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

final class JeiTitleIndexFile {
    private JeiTitleIndexFile() {}

    static DataInputStream read(String name) throws IOException {
        return new DataInputStream(new GZIPInputStream(new BufferedInputStream(Files.newInputStream(path(name)))));
    }

    static void write(String name, Encoder encode) throws IOException {
        Path target = path(name);
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), name, ".tmp");
        try {
            try (var output = new DataOutputStream(new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(temp))))) {
                encode.write(output);
            }
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static Path path(String name) {
        return FMLPaths.CONFIGDIR.get().resolve("auram").resolve(name);
    }

    @FunctionalInterface
    interface Encoder {
        void write(DataOutputStream output) throws IOException;
    }
}
