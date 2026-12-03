package art.arcane.auram.smoke;

import art.arcane.auram.smoke.mixin.PregenChunkAccess;
import com.mojang.datafixers.util.Either;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.minecraft.world.level.chunk.storage.ChunkStorage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.level.ChunkDataEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.locks.LockSupport;

/**
 * Generates fixed Overworld grids to CARVERS, before any decoration, through the normal concurrent
 * chunk pipeline, then saves them. Pre-decoration output is deterministic, so two worlds from
 * equivalent jars must match exactly with tools/compare_saved_chunks.py.
 */
public final class PregenParitySmoke {
    private static final String AREAS = System.getProperty("auram.smoke.parityAreas", "88,88;1500,1500;-700,2200");
    private static final int SIZE = Integer.getInteger("auram.smoke.paritySize", 12);
    private static final int PENDING = Integer.getInteger("auram.smoke.parityPending", 96);
    private static final ChunkStatus STATUS = ChunkStatus.byName(System.getProperty("auram.smoke.parityStatus", "carvers"));

    private PregenParitySmoke() {}

    public static void run(MinecraftServer server) throws Exception {
        ServerLevel level = server.overworld();
        var chunkSource = level.getChunkSource();
        var probe = (PregenChunkAccess) chunkSource;
        Path regionPath = Path.of("pregen-parity-world", "region");
        List<ChunkPos> targets = new ArrayList<>();
        for (String area : AREAS.split(";")) {
            String[] origin = area.split(",");
            int originX = Integer.parseInt(origin[0].trim()), originZ = Integer.parseInt(origin[1].trim());
            for (int dz = 0; dz < SIZE; dz++) for (int dx = 0; dx < SIZE; dx++) {
                targets.add(new ChunkPos(originX + dx, originZ + dz));
            }
        }
        long started = System.nanoTime();
        boolean checkLayerScan = Boolean.getBoolean("auram.smoke.checkLayerScan");
        boolean checkArchPrefilter = Boolean.getBoolean("auram.smoke.checkArchPrefilter");
        ChunkAccess archProbe = null;
        var layerGrid = new HashMap<ChunkPos, ChunkAccess>();
        List<ChunkPos> layerPositions = checkLayerScan ? firstThreeByThree(targets) : List.of();
        List<CompletableFuture<Either<ChunkAccess, ChunkHolder.ChunkLoadingFailure>>> pending = new ArrayList<>();
        int next = 0;
        try (var storage = new ChunkStorage(regionPath, server.getFixerUpper(), false)) {
            while (next < targets.size() || !pending.isEmpty()) {
                while (next < targets.size() && pending.size() < PENDING) {
                    ChunkPos target = targets.get(next++);
                    pending.add(probe.auramSmoke$requestChunk(target.x, target.z, STATUS, true));
                }
                while (pending.stream().noneMatch(CompletableFuture::isDone)) {
                    if (Thread.currentThread().isInterrupted()) throw new InterruptedException("Parity run interrupted");
                    if (!chunkSource.pollTask()) LockSupport.parkNanos(100_000);
                }
                for (var iterator = pending.iterator(); iterator.hasNext(); ) {
                    var future = iterator.next();
                    if (!future.isDone()) continue;
                    iterator.remove();
                    var result = future.join();
                    ChunkAccess chunk = result.left().orElseThrow(() -> new AssertionError("Chunk load failed: " + result));
                    if (chunk.getStatus() != STATUS) {
                        throw new AssertionError("Expected " + STATUS + " at " + chunk.getPos() + ", got " + chunk.getStatus());
                    }
                    if (checkArchPrefilter && chunk.getPos().equals(targets.get(0))) archProbe = chunk;
                    if (layerPositions.contains(chunk.getPos())) layerGrid.put(chunk.getPos(), chunk);
                    var tag = ChunkSerializer.write(level, chunk);
                    var chunkLevel = chunk.getWorldForge();
                    MinecraftForge.EVENT_BUS.post(new ChunkDataEvent.Save(chunk,
                            chunkLevel != null ? chunkLevel : level, tag));
                    storage.write(chunk.getPos(), tag);
                }
            }
            storage.flushWorker();
            for (ChunkPos target : targets) {
                var tag = storage.read(target).join().orElseThrow(() -> new AssertionError("Missing saved chunk " + target));
                if (ChunkStatus.byName(tag.getString("Status")) != STATUS) {
                    throw new AssertionError("Wrong saved status at " + target + ": " + tag.getString("Status"));
                }
            }
        }
        double seconds = (System.nanoTime() - started) / 1e9;
        if (checkArchPrefilter) StructurePrefilterSmoke.run(level, archProbe);
        if (checkLayerScan) LayerScanSmoke.run(level, layerPositions.stream().map(layerGrid::get).toList());
        StringBuilder csv = new StringBuilder("chunk_x,chunk_z\n");
        for (ChunkPos target : targets) csv.append(target.x).append(',').append(target.z).append('\n');
        Files.writeString(Path.of("pregen-chunks.csv"), csv);
        Files.writeString(Path.of("pregen-parity.json"), String.format(java.util.Locale.ROOT,
                "{\n  \"status\": \"%s\",\n  \"chunks\": %d,\n  \"seconds\": %.3f\n}\n", STATUS.toString(), targets.size(), seconds));
    }

    private static List<ChunkPos> firstThreeByThree(List<ChunkPos> targets) {
        if (SIZE < 3) throw new IllegalArgumentException("Layer scan smoke requires a parity grid of at least 3×3");
        List<ChunkPos> positions = new ArrayList<>(9);
        for (int row = 0; row < 3; row++) positions.addAll(targets.subList(row * SIZE, row * SIZE + 3));
        return positions;
    }
}
