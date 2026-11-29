package art.arcane.auram.client.model;

import com.mojang.logging.LogUtils;
import com.mojang.math.Transformation;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.model.BlockElementRotation;
import net.minecraft.core.Direction;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.versions.forge.ForgeVersion;
import org.joml.Matrix4f;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Transformed positions for ordinary block-element faces, independent of textures and atlas layout. */
public final class StaticFaceCache {
    private static final int FORMAT = 1;
    private static final int KEY_WORDS = 30;
    private static final int POSITION_WORDS = 12;
    private static final int MAX_ENTRIES = 16_384;
    private static final String MODE = System.getProperty("auram.staticModelCache", "off");
    public static final boolean ENABLED = MODE.equals("on") || MODE.equals("verify");
    public static final boolean VERIFY = MODE.equals("verify");
    private static final boolean STATS = VERIFY || Boolean.getBoolean("auram.staticModelCache.stats");
    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final AtomicBoolean WRITE_QUEUED = new AtomicBoolean();
    private static final ThreadLocal<Boolean> ELEMENTS = new ThreadLocal<>();
    private static final LongAdder HITS = new LongAdder();
    private static final LongAdder DISK_HITS = new LongAdder();
    private static final LongAdder MISSES = new LongAdder();
    private static volatile Store store;

    private StaticFaceCache() {}

    public static boolean enterElements() {
        boolean nested = inElements();
        if (!nested) ELEMENTS.set(true);
        return nested;
    }

    public static void exitElements(boolean nested) {
        if (!nested) ELEMENTS.remove();
    }

    public static boolean active(Transformation transform, BlockElementRotation rotation) {
        return store != null && (rotation != null || transform != Transformation.identity()) && inElements();
    }

    private static boolean inElements() {
        return Boolean.TRUE.equals(ELEMENTS.get());
    }

    public static void start() {
        if (ENABLED && STARTED.compareAndSet(false, true)) {
            Worker.EXECUTOR.execute(() -> {
                Path file = FMLPaths.GAMEDIR.get().resolve("auram-cache/static-faces.gz");
                try {
                    byte[] signature = signature();
                    var entries = read(file, signature);
                    store = new Store(file, signature, entries);
                    if (STATS) LogUtils.getLogger().info("Auram static face cache loaded {} entries", entries.size());
                    if (STATS) Worker.EXECUTOR.scheduleAtFixedRate(StaticFaceCache::report, 2, 3, TimeUnit.SECONDS);
                } catch (IOException | RuntimeException error) {
                    LogUtils.getLogger().debug("Static face cache unavailable", error);
                }
            });
        }
    }

    public static Key key(float[] shape, Direction face, Transformation transform, BlockElementRotation rotation) {
        int[] words = new int[KEY_WORDS];
        for (int i = 0; i < 6; i++) words[i] = Float.floatToRawIntBits(shape[i]);
        words[6] = face.ordinal();
        words[7] = rotation == null ? -1 : rotation.axis().ordinal();
        if (rotation != null) {
            words[8] = Float.floatToRawIntBits(rotation.angle());
            words[9] = rotation.rescale() ? 1 : 0;
            words[10] = Float.floatToRawIntBits(rotation.origin().x());
            words[11] = Float.floatToRawIntBits(rotation.origin().y());
            words[12] = Float.floatToRawIntBits(rotation.origin().z());
        }
        // Forge's transform has a distinct fast path for the identity singleton.
        if (transform != Transformation.identity()) {
            words[13] = 1;
            Matrix4f matrix = transform.getMatrix();
            for (int column = 0; column < 4; column++) {
                for (int row = 0; row < 4; row++) {
                    words[14 + column * 4 + row] = Float.floatToRawIntBits(matrix.get(column, row));
                }
            }
        }
        return new Key(words);
    }

    public static int[] find(Key key) {
        Entry entry = store.entries.get(key);
        if (entry == null) {
            if (STATS) MISSES.increment();
            return null;
        }
        if (STATS) {
            HITS.increment();
            if (entry.fromDisk) DISK_HITS.increment();
        }
        return entry.positions;
    }

    public static void remember(Key key, int[] vertices) {
        if (vertices.length != 32) return;
        var entries = store.entries;
        if (entries.size() >= MAX_ENTRIES) return;
        int[] positions = new int[POSITION_WORDS];
        for (int i = 0; i < 4; i++) System.arraycopy(vertices, i * 8, positions, i * 3, 3);
        if (entries.putIfAbsent(key, new Entry(positions, false)) == null && WRITE_QUEUED.compareAndSet(false, true)) {
            Worker.EXECUTOR.schedule(StaticFaceCache::save, 1, TimeUnit.SECONDS);
        }
    }

    private static byte[] signature() throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
        add(digest, SharedConstants.getCurrentVersion().getId());
        add(digest, ForgeVersion.getVersion());
        add(digest, System.getProperty("os.arch", ""));
        add(digest, System.getProperty("joml.useMathFma", ""));
        add(digest, System.getProperty("joml.fastmath", ""));
        add(digest, System.getProperty("joml.sinLookup", ""));
        Path mods = FMLPaths.MODSDIR.get();
        try (var files = Files.list(mods)) {
            for (Path jar : files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                    .sorted().toList()) {
                add(digest, jar.getFileName().toString());
                add(digest, Long.toString(Files.size(jar)));
                try (var input = new DigestInputStream(Files.newInputStream(jar), digest)) {
                    input.transferTo(OutputStream.nullOutputStream());
                }
            }
        }
        return digest.digest();
    }

    private static void add(MessageDigest digest, String value) {
        digest.update(value.getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
    }

    private static ConcurrentHashMap<Key, Entry> read(Path file, byte[] signature) {
        var entries = new ConcurrentHashMap<Key, Entry>();
        if (!Files.isRegularFile(file)) return entries;
        try (var input = new DataInputStream(new GZIPInputStream(new BufferedInputStream(Files.newInputStream(file))))) {
            if (input.readInt() != FORMAT || !Arrays.equals(signature, input.readNBytes(signature.length))) return entries;
            int count = input.readInt();
            if (count < 0 || count > MAX_ENTRIES) throw new IOException("Invalid static face count");
            for (int i = 0; i < count; i++) {
                int[] key = new int[KEY_WORDS];
                int[] positions = new int[POSITION_WORDS];
                for (int j = 0; j < key.length; j++) key[j] = input.readInt();
                for (int j = 0; j < positions.length; j++) positions[j] = input.readInt();
                entries.put(new Key(key), new Entry(positions, true));
            }
            if (input.read() != -1) throw new IOException("Unexpected static face cache data");
            return entries;
        } catch (IOException error) {
            LogUtils.getLogger().debug("Ignoring unreadable static face cache", error);
            return new ConcurrentHashMap<>();
        }
    }

    private static void save() {
        WRITE_QUEUED.set(false);
        Store current = store;
        var snapshot = current.entries.entrySet().stream().limit(MAX_ENTRIES).toList();
        Path temp = null;
        try {
            Files.createDirectories(current.file.getParent());
            temp = Files.createTempFile(current.file.getParent(), "static-faces-", ".tmp");
            try (var output = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(temp))))) {
                output.writeInt(FORMAT);
                output.write(current.signature);
                output.writeInt(snapshot.size());
                for (var entry : snapshot) {
                    for (int word : entry.getKey().words) output.writeInt(word);
                    for (int word : entry.getValue().positions) output.writeInt(word);
                }
            }
            Files.move(temp, current.file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException error) {
            LogUtils.getLogger().debug("Could not save static face cache", error);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // An interrupted write is never read as a cache.
                }
            }
        }
    }

    private static void report() {
        LogUtils.getLogger().info("Auram static face cache entries={} hits={} diskHits={} misses={}",
                store.entries.size(), HITS.sum(), DISK_HITS.sum(), MISSES.sum());
    }

    public static final class Key {
        private final int[] words;
        private final int hash;

        private Key(int[] words) {
            this.words = words;
            hash = Arrays.hashCode(words);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && hash == key.hash && Arrays.equals(words, key.words);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    private record Entry(int[] positions, boolean fromDisk) {}

    private record Store(Path file, byte[] signature, ConcurrentHashMap<Key, Entry> entries) {}

    private static final class Worker {
        private static final ScheduledExecutorService EXECUTOR = Executors.newSingleThreadScheduledExecutor(action -> {
            Thread thread = new Thread(action, "Auram static model cache");
            thread.setDaemon(true);
            return thread;
        });
    }
}
