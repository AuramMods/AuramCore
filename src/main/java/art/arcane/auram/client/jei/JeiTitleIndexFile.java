package art.arcane.auram.client.jei;

import art.arcane.auram.join.JoinSnapshots;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

final class JeiTitleIndexFile {
    private JeiTitleIndexFile() {}

    static DataInputStream read(String name) throws IOException {
        InputStream opened = new BufferedInputStream(Files.newInputStream(path(name)));
        try {
            var input = new DataInputStream(new GZIPInputStream(opened));
            opened = input;
            if (!input.readUTF().equals(fingerprint())) throw new IOException("JEI index inputs have changed");
            return input;
        } catch (IOException | RuntimeException e) {
            try {
                opened.close();
            } catch (IOException closeError) {
                e.addSuppressed(closeError);
            }
            throw e;
        }
    }

    static void write(String name, Encoder encode) throws IOException {
        Path target = path(name);
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), name, ".tmp");
        try {
            try (var output = new DataOutputStream(new GZIPOutputStream(new BufferedOutputStream(Files.newOutputStream(temp))))) {
                output.writeUTF(fingerprint());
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

    // Both callers perform file I/O on the worker. Live crafting still validates
    // the resolved inputs and output of each recipe against the joined world.
    private static String fingerprint() throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        try (var out = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
            out.writeUTF("auram:jei-title-index/2");
            out.writeUTF(JoinSnapshots.portableClientDigest());
            var mods = ModList.get().getMods().stream().sorted(Comparator.comparing(mod -> mod.getModId())).toList();
            out.writeInt(mods.size());
            for (var mod : mods) {
                out.writeUTF(mod.getModId());
                out.writeUTF(mod.getVersion().toString());
            }
            Path config = FMLPaths.CONFIGDIR.get();
            addInput(out, config, config.resolve("jei/jei-client.ini"));
            Path game = FMLPaths.GAMEDIR.get();
            for (String directory : List.of("scripts", "kubejs/startup_scripts", "kubejs/server_scripts", "kubejs/client_scripts")) {
                Path root = game.resolve(directory);
                if (!Files.isDirectory(root)) continue;
                try (var paths = Files.walk(root)) {
                    for (Path path : paths.filter(Files::isRegularFile).sorted().toList()) addInput(out, game, path);
                }
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static void addInput(DataOutputStream out, Path root, Path file) throws IOException {
        out.writeUTF(root.relativize(file).toString());
        if (!Files.isRegularFile(file)) {
            out.writeLong(-1);
            return;
        }
        out.writeLong(Files.size(file));
        Files.copy(file, out);
    }

    private static Path path(String name) {
        return FMLPaths.CONFIGDIR.get().resolve("auram").resolve(name);
    }

    @FunctionalInterface
    interface Encoder {
        void write(DataOutputStream output) throws IOException;
    }
}
