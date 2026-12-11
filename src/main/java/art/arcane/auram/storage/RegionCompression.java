package art.arcane.auram.storage;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

@Mod.EventBusSubscriber(modid = "auram")
public final class RegionCompression {
    private static final org.slf4j.Logger LOG = LogUtils.getLogger();
    private static final Pattern REGION = Pattern.compile("r\\.(-?\\d{1,7})\\.(-?\\d{1,7})\\.(mca|auram)");
    private static final long QUIET_MILLIS = TimeUnit.MINUTES.toMillis(2);
    private static final long INVENTORY_NANOS = TimeUnit.SECONDS.toNanos(45);
    private static final Map<Path, List<RegionStorageGate>> STORAGES = new ConcurrentHashMap<>();
    private static volatile RegionCompression active;

    private final MinecraftServer server;
    private final Path root;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "Auram cold regions");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private final ArrayDeque<Candidate> candidates = new ArrayDeque<>();
    private final Map<Path, Stamp> unchanged = new HashMap<>();
    private final RegionCompressionReport reports = new RegionCompressionReport();
    private volatile boolean singleplayerEnabled;
    private volatile Job job;
    private CompletableFuture<Prepared> preparation;
    private CompletableFuture<Void> publication;
    private CompletableFuture<Inventory> scan;
    private long nextScan;

    private RegionCompression(MinecraftServer server) {
        this.server = server;
        this.root = absolute(server.getWorldPath(LevelResource.ROOT));
    }

    record Stamp(long bytes, FileTime modified, Object key) {
        static Stamp read(Path path) throws IOException {
            return of(Files.readAttributes(path, BasicFileAttributes.class));
        }

        static Stamp of(BasicFileAttributes attrs) {
            return new Stamp(attrs.size(), attrs.lastModifiedTime(), attrs.fileKey());
        }
    }

    enum Action { MIGRATE, COMPACT, RECOVER }

    record Candidate(ResourceKey<Level> dimension, Path anvil, Path source, Path target,
                     int regionX, int regionZ, Stamp stamp, Action action) {}

    public static final class Job {
        private final Candidate candidate;
        private final List<RegionStorageGate> owners;
        private Stamp sourceStamp;
        private Stamp recoveryTarget;
        private final AtomicBoolean invalidated = new AtomicBoolean();

        private Job(Candidate candidate, List<RegionStorageGate> owners) {
            this.candidate = candidate;
            this.owners = owners;
            this.sourceStamp = candidate.stamp;
        }

        public int regionX() { return candidate.regionX; }
        public int regionZ() { return candidate.regionZ; }
        public boolean current() throws IOException {
            if (invalidated.get() || STORAGES.get(candidate.source.getParent()) != owners) return false;
            try {
                if (!sourceStamp.equals(Stamp.read(candidate.source))) return false;
                return switch (candidate.action) {
                    case MIGRATE -> Files.notExists(candidate.target);
                    case COMPACT -> Files.notExists(candidate.anvil);
                    case RECOVER -> recoveryTarget == null || recoveryTarget.equals(Stamp.read(candidate.target));
                };
            } catch (NoSuchFileException gone) {
                return false;
            }
        }

        private boolean snapshot() throws IOException {
            return owners.get(0).auram$withRegionClosed(this, () -> {
                // Vanilla pads the last MCA sector on close. Build from its post-close contents.
                sourceStamp = Stamp.read(candidate.source);
                if (candidate.action == Action.RECOVER) recoveryTarget = Stamp.read(candidate.target);
                return current();
            });
        }

        boolean install(Prepared prepared) throws IOException {
            return owners.get(0).auram$withRegionClosed(this, () -> {
                // Pin the sole storage owner until the verified handoff finishes.
                synchronized (STORAGES) {
                    if (!current()) return false;
                    if (candidate.action == Action.COMPACT) {
                        Files.move(prepared.staged, candidate.target, StandardCopyOption.ATOMIC_MOVE,
                                StandardCopyOption.REPLACE_EXISTING);
                        return true;
                    }
                    try (var directory = FileChannel.open(candidate.target.getParent())) {
                        if (candidate.action == Action.MIGRATE) {
                            Files.move(prepared.staged, candidate.target, StandardCopyOption.ATOMIC_MOVE);
                        }
                        directory.force(true);
                        if (!sourceStamp.equals(Stamp.read(candidate.source))) return false;
                        Files.delete(candidate.source);
                    }
                    return true;
                }
            });
        }
    }

    record Prepared(Path staged, int chunks, long bytes, boolean verified) {
        private static final Prepared SKIP = new Prepared(null, 0, 0, false);
    }

    private record Inventory(long totalBytes, Map<String, Long> dimensionBytes,
                             List<Candidate> candidates) {}

    public static void register(Path folder, RegionStorageGate storage) {
        if (!folder.endsWith("region")) return;
        Path path = absolute(folder);
        synchronized (STORAGES) {
            var owners = new ArrayList<>(STORAGES.getOrDefault(path, List.of()));
            owners.add(storage);
            STORAGES.put(path, List.copyOf(owners));
        }
    }

    public static void unregister(Path folder, RegionStorageGate storage) {
        if (!folder.endsWith("region")) return;
        Path path = absolute(folder);
        synchronized (STORAGES) {
            var owners = new ArrayList<>(STORAGES.getOrDefault(path, List.of()));
            if (!owners.remove(storage)) return;
            if (owners.isEmpty()) STORAGES.remove(path);
            else STORAGES.put(path, List.copyOf(owners));
        }
    }

    public static void accessed(Path anvil) {
        var session = active;
        var current = session == null ? null : session.job;
        if (current != null && current.candidate.anvil.equals(absolute(anvil))) current.invalidated.set(true);
    }

    public static void setVoxySingleplayer(boolean enabled) {
        var session = active;
        if (session != null) session.singleplayerEnabled = enabled;
    }

    public static boolean writesPacked() {
        var session = active;
        return session != null && session.enabled();
    }

    public static String decorateVoxyReport(String report, long elapsedNanos) {
        var session = active;
        return session == null ? report : session.reports.decorate(report, elapsedNanos);
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        active = new RegionCompression(event.getServer());
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        var session = active;
        if (session == null || session.server != event.getServer()) return;
        active = null;
        if (session.job != null) session.job.invalidated.set(true);
        if (session.preparation != null) session.preparation.thenAccept(RegionCompression::discard);
        session.worker.shutdown();
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        var session = active;
        if (session != null && session.server == event.getServer() && event.phase == TickEvent.Phase.END) session.tick();
    }

    private void tick() {
        if (scan != null && scan.isDone()) {
            var inventory = scan.getNow(null);
            scan = null;
            if (inventory != null) {
                candidates.clear();
                candidates.addAll(inventory.candidates);
            }
        }
        var pending = job;
        if (pending != null && !eligible(pending.candidate)) pending.invalidated.set(true);
        if (preparation != null && preparation.isDone()) {
            var prepared = preparation.join();
            preparation = null;
            if (prepared != null && prepared.verified) {
                publication = CompletableFuture.runAsync(() -> publish(pending, prepared), worker);
            } else {
                if (prepared == Prepared.SKIP && !pending.invalidated.get()) {
                    if (unchanged.size() >= 16384) unchanged.clear();
                    unchanged.put(pending.candidate.source, pending.sourceStamp);
                }
                job = null;
            }
        }
        if (publication != null && publication.isDone()) {
            publication.join();
            publication = null;
            job = null;
        }

        if (server.getTickCount() % 20 != 0) return;
        if (job != null) return;
        long now = System.nanoTime();
        if (scan == null && now - nextScan >= 0) {
            nextScan = now + INVENTORY_NANOS;
            var folders = new HashMap<Path, ResourceKey<Level>>();
            for (ServerLevel level : server.getAllLevels()) {
                var dimension = level.dimension();
                folders.put(absolute(DimensionType.getStorageFolder(dimension, root)), dimension);
            }
            var ignored = Map.copyOf(unchanged);
            scan = CompletableFuture.supplyAsync(() -> {
                var inventory = scan(folders, ignored);
                if (inventory != null) reports.inventory(inventory.totalBytes, inventory.dimensionBytes);
                return inventory;
            }, worker);
            return;
        }

        if (scan != null || !enabled() || server.getAverageTickTime() >= 40.0f) return;
        for (int remaining = Math.min(256, candidates.size()); remaining > 0; remaining--) {
            var next = candidates.removeFirst();
            if (!eligible(next)) {
                candidates.addLast(next);
                continue;
            }
            var current = jobFor(next);
            if (current == null) continue;
            job = current;
            preparation = CompletableFuture.supplyAsync(() -> prepare(current), worker);
            return;
        }
    }

    static Job jobFor(Candidate candidate) {
        var owners = STORAGES.get(candidate.source.getParent());
        return owners != null && owners.size() == 1 ? new Job(candidate, owners) : null;
    }

    private boolean enabled() {
        return server.isDedicatedServer() || singleplayerEnabled;
    }

    private boolean eligible(Candidate candidate) {
        if (!enabled()) return false;
        var level = server.getLevel(candidate.dimension);
        return level != null && level.players().isEmpty()
                && !((RegionOccupancy) level.getChunkSource().chunkMap).auram$hasRegionTickets(candidate.regionX, candidate.regionZ);
    }

    private Inventory scan(Map<Path, ResourceKey<Level>> folders, Map<Path, Stamp> ignored) {
        var dimensions = folders.entrySet().stream()
                .sorted(Comparator.comparingInt((Map.Entry<Path, ResourceKey<Level>> entry) -> entry.getKey().getNameCount()).reversed())
                .toList();
        var sizes = new HashMap<String, Long>();
        for (var dimension : folders.values()) sizes.put(dimension.location().toString(), 0L);
        var found = new ArrayList<Candidate>();
        var packed = new java.util.HashSet<Path>();
        long[] total = {0};
        long now = System.currentTimeMillis();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) {
                    if (!attrs.isRegularFile() || path.getFileName().toString().startsWith(".auram-staged-")) return FileVisitResult.CONTINUE;
                    total[0] += attrs.size();
                    for (var entry : dimensions) {
                        if (!path.startsWith(entry.getKey())) continue;
                        Path relative = entry.getKey().relativize(path);
                        if (!entry.getKey().equals(root) || belongsToOverworld(relative)) {
                            sizes.merge(entry.getValue().location().toString(), attrs.size(), Long::sum);
                        }
                        break;
                    }
                    if (!path.getParent().endsWith("region")) return FileVisitResult.CONTINUE;
                    var dimension = folders.get(path.getParent().getParent());
                    if (dimension == null) return FileVisitResult.CONTINUE;
                    var name = REGION.matcher(path.getFileName().toString());
                    if (!name.matches()) return FileVisitResult.CONTINUE;
                    boolean migrates = name.group(3).equals("mca");
                    var anvil = path.getParent().resolve("r." + name.group(1) + "." + name.group(2) + ".mca");
                    if (!migrates) packed.add(anvil);
                    var stamp = Stamp.of(attrs);
                    if (attrs.size() > (migrates ? 8192 : 264) && now - stamp.modified.toMillis() >= QUIET_MILLIS
                            && !Objects.equals(stamp, ignored.get(path))) {
                        found.add(new Candidate(dimension, anvil, path, PackedRegion.alternate(anvil),
                                Integer.parseInt(name.group(1)), Integer.parseInt(name.group(2)), stamp,
                                migrates ? Action.MIGRATE : Action.COMPACT));
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path path, IOException failure) throws IOException {
                    if (failure instanceof java.nio.file.NoSuchFileException) return FileVisitResult.CONTINUE;
                    throw failure;
                }
            });
        } catch (IOException | UncheckedIOException failure) {
            LOG.warn("Could not measure save storage for {}", root, failure);
            return null;
        }
        var duplicates = new java.util.HashSet<Path>();
        found.replaceAll(candidate -> {
            if (candidate.action != Action.MIGRATE || !packed.contains(candidate.anvil)) return candidate;
            duplicates.add(candidate.anvil);
            return new Candidate(candidate.dimension, candidate.anvil, candidate.source, candidate.target,
                    candidate.regionX, candidate.regionZ, candidate.stamp, Action.RECOVER);
        });
        found.removeIf(candidate -> candidate.action == Action.COMPACT && duplicates.contains(candidate.anvil));
        found.sort(Comparator.comparingInt((Candidate candidate) -> candidate.action == Action.RECOVER ? 0 : 1)
                .thenComparing(Comparator.comparingLong((Candidate candidate) -> candidate.stamp.bytes).reversed())
                .thenComparing(candidate -> candidate.source));
        return new Inventory(total[0], Map.copyOf(sizes), found);
    }

    private static boolean belongsToOverworld(Path relative) {
        return switch (relative.getName(0).toString()) {
            case "region", "entities", "poi", "data" -> true;
            default -> false;
        };
    }

    private static Path absolute(Path path) {
        return path.toAbsolutePath().normalize();
    }

    static Prepared prepare(Job current) {
        var candidate = current.candidate;
        Path staged = null;
        try {
            if (!current.snapshot()) return null;
            if (candidate.action == Action.RECOVER) {
                try (var source = new AnvilChunks(candidate.source);
                     var packed = new PackedRegion(candidate.target, false)) {
                    if (!packed.matchesBase(source, current.invalidated::get)) {
                        if (!current.current()) return null;
                        LOG.warn("Keeping both region files because their terrain differs: {}", candidate.anvil);
                        return Prepared.SKIP;
                    }
                }
                return new Prepared(null, 0, 0, true);
            }
            staged = Files.createTempFile(candidate.source.getParent(), ".auram-staged-", ".tmp");
            PackedRegion.Verification expected;
            if (candidate.action == Action.COMPACT) {
                try (var original = new PackedRegion(candidate.source, false)) {
                    if (original.journalBytes() == 0) return Prepared.SKIP;
                    expected = PackedRegion.build(staged, original::chunk, 9, current.invalidated::get);
                }
            } else {
                try (var original = new AnvilChunks(candidate.source)) {
                    expected = PackedRegion.build(staged, original, 9, current.invalidated::get);
                }
            }
            long bytes = Files.size(staged);
            if (bytes >= candidate.stamp.bytes) return Prepared.SKIP;
            try (var copy = new PackedRegion(staged, false)) {
                if (!expected.equals(copy.verify(current.invalidated::get))) throw new IOException("Region verification failed");
            }
            if (candidate.action == Action.MIGRATE) {
                try (var directory = FileChannel.open(candidate.target.getParent())) {
                    directory.force(true);
                }
            }
            if (!current.current()) return null;
            var output = new Prepared(staged, expected.chunks(), bytes, true);
            staged = null;
            return output;
        } catch (NoSuchFileException gone) {
            return null;
        } catch (IOException | RuntimeException failure) {
            if (current.invalidated.get()) return null;
            LOG.warn("Skipping Auram compression of {}: {}", candidate.source, failure.toString());
            return Prepared.SKIP;
        } finally {
            deleteStaged(staged);
        }
    }

    private void publish(Job current, Prepared prepared) {
        var candidate = current.candidate;
        try {
            if (current.install(prepared)) {
                reports.completed(candidate.dimension.location().toString(), prepared.chunks, candidate.stamp.bytes - prepared.bytes);
            }
        } catch (IOException | RuntimeException failure) {
            LOG.warn("Could not finish packing region {}", candidate.target, failure);
        } finally {
            discard(prepared);
        }
    }

    private static void discard(Prepared prepared) {
        if (prepared != null) deleteStaged(prepared.staged);
    }

    private static void deleteStaged(Path path) {
        if (path == null) return;
        try { Files.deleteIfExists(path); } catch (IOException failure) {
            LOG.warn("Could not remove staged region {}", path, failure);
        }
    }
}
