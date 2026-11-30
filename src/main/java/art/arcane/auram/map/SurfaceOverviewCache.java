package art.arcane.auram.map;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/** On-disk downsampled terrain, isolated from the detailed terrain cache. */
public final class SurfaceOverviewCache {
    private final Path root;

    public SurfaceOverviewCache(Path root) {
        this.root = root;
    }

    public SurfaceOverview read(SurfaceOverview.Key key) {
        try (var input = new BufferedInputStream(Files.newInputStream(path(key)))) {
            return SurfaceOverview.read(input);
        } catch (IOException missingOrInvalid) {
            return null;
        }
    }

    public void save(SurfaceOverview.Key key, byte[] bytes) throws IOException {
        Path file = path(key);
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "tile-", ".tmp");
        try {
            Files.write(temp, bytes);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public SurfaceOverview local(SurfaceOverview.Key key, boolean rebuild) throws IOException {
        var cached = read(key);
        if (cached != null && !rebuild) return cached;
        Map<SurfaceTile.Key, SurfaceTile.Version> versions = new HashMap<>();
        for (int z = 0; z < key.span(); z++) {
            for (int x = 0; x < key.span(); x++) {
                var source = key.source(x, z);
                try (var input = new BufferedInputStream(Files.newInputStream(sourcePath(source)))) {
                    versions.put(source, SurfaceTile.readVersion(input));
                } catch (IOException missingOrInvalid) {
                    // Missing terrain keeps its transparent pixels in the overview.
                }
            }
        }
        long revision = SurfaceOverview.revision(key, versions::get);
        if (revision == 0 || cached != null && cached.revision() == revision) return cached;
        var tile = build(key, versions::get, false, revision);
        if (tile == null) return cached;
        save(key, encode(tile));
        return tile;
    }

    byte[] server(SurfaceOverview.Key key, Function<SurfaceTile.Key, SurfaceTile.Version> versions,
                  long known) throws IOException {
        long revision = SurfaceOverview.revision(key, versions);
        if (revision == 0 || revision == known) return new byte[0];
        try (var input = Files.newInputStream(path(key))) {
            byte[] encoded = input.readNBytes(SurfaceOverview.MAX_BYTES + 1);
            if (encoded.length <= SurfaceOverview.MAX_BYTES
                    && decode(encoded).revision() == revision) return encoded;
        } catch (IOException missingOrInvalid) {
            // Recreate from original tiles.
        }
        var tile = build(key, versions, true, revision);
        if (tile == null) return new byte[0];
        byte[] bytes = encode(tile);
        if (bytes.length > SurfaceOverview.MAX_BYTES) throw new IOException("Oversized surface overview");
        save(key, bytes);
        return bytes;
    }

    private SurfaceOverview build(SurfaceOverview.Key key, Function<SurfaceTile.Key, SurfaceTile.Version> versions,
                                  boolean authoritative, long expected) throws IOException {
        var sampled = new SurfaceColumns(SurfaceOverview.SIZE * SurfaceOverview.SIZE);
        boolean any = false;
        for (int z = 0; z < key.span(); z++) {
            for (int x = 0; x < key.span(); x++) {
                var source = key.source(x, z);
                var version = versions.apply(source);
                if (version == null || version.detailed() == 0) continue;
                try (var input = new BufferedInputStream(Files.newInputStream(sourcePath(source)))) {
                    var tile = SurfaceTile.read(input);
                    if (!version.equals(tile.version())) return null;
                    SurfaceOverview.sample(sampled, key, x, z, tile);
                    any = true;
                } catch (IOException unreadable) {
                    if (authoritative) throw unreadable;
                    return null;
                }
            }
        }
        if (!any) return null;
        if (authoritative && SurfaceOverview.revision(key, versions) != expected) return null;
        return new SurfaceOverview(expected, sampled);
    }

    public static SurfaceOverview decode(byte[] bytes) throws IOException {
        return SurfaceOverview.read(new ByteArrayInputStream(bytes));
    }

    private static byte[] encode(SurfaceOverview tile) throws IOException {
        var buffer = new ByteArrayOutputStream();
        tile.write(new BufferedOutputStream(buffer));
        return buffer.toByteArray();
    }

    private Path path(SurfaceOverview.Key key) {
        return root.resolve("overview-v2").resolve(directory(key.dimension())).resolve(
                key.level() + "." + key.x() + "." + key.z() + ".aso");
    }

    private Path sourcePath(SurfaceTile.Key key) {
        return root.resolve(directory(key.dimension())).resolve(key.x() + "." + key.z() + ".amt");
    }

    private static String directory(net.minecraft.resources.ResourceLocation dimension) {
        return dimension.getNamespace() + '~' + dimension.getPath().replace('/', '~');
    }
}
