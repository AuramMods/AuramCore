package art.arcane.auram.storage;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static art.arcane.auram.storage.RegionCompression.Action.MIGRATE;
import static art.arcane.auram.storage.RegionCompression.Action.RECOVER;
import static org.junit.Assert.*;

public class RegionCompressionTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();
    private Path folder;
    private Path anvil;
    private Path packed;
    private RegionFile cached;
    private final RegionStorageGate storage = (job, action) -> {
        if (!job.current()) return false;
        if (cached != null) {
            cached.close();
            cached = null;
        }
        return action.run();
    };

    @Before
    public void openRegion() throws IOException {
        folder = temp.newFolder("region").toPath().toAbsolutePath().normalize();
        anvil = folder.resolve("r.0.0.mca");
        packed = PackedRegion.alternate(anvil);
        writeChunk(0, 11);
        RegionCompression.register(folder, storage);
    }

    @After
    public void closeRegion() throws IOException {
        RegionCompression.unregister(folder, storage);
        if (cached != null) cached.close();
    }

    private void writeChunk(int slot, int value) throws IOException {
        if (cached == null) cached = new RegionFile(anvil, folder, false);
        try (var out = cached.getChunkDataOutputStream(new ChunkPos(slot, 0))) {
            out.writeByte(value);
        }
    }

    private RegionCompression.Job job(RegionCompression.Action action) throws IOException {
        return RegionCompression.jobFor(new RegionCompression.Candidate(null, anvil, anvil, packed,
                0, 0, RegionCompression.Stamp.read(anvil), action));
    }

    @Test
    public void closingAnUnpaddedMcaDoesNotInvalidateItsMigration() throws IOException {
        long openSize = Files.size(anvil);
        var job = job(MIGRATE);
        var prepared = RegionCompression.prepare(job);
        assertTrue(Files.size(anvil) > openSize);
        assertTrue(job.install(prepared));
        assertFalse(Files.exists(anvil));
        try (var region = new PackedRegion(packed, false)) {
            assertArrayEquals(new byte[]{11}, region.chunk(0));
        }
    }

    @Test
    public void writesBeforeSnapshotOrAfterVerificationKeepTheMcaAndCanRetry() throws IOException {
        var stale = job(MIGRATE);
        writeChunk(1, 12);
        assertNull(RegionCompression.prepare(stale));

        var job = job(MIGRATE);
        var prepared = RegionCompression.prepare(job);
        writeChunk(2, 13);
        assertFalse(job.install(prepared));
        assertFalse(Files.exists(packed));
        assertTrue(Files.exists(anvil));

        var retry = job(MIGRATE);
        assertTrue(retry.install(RegionCompression.prepare(retry)));
        try (var region = new PackedRegion(packed, false)) {
            assertArrayEquals(new byte[]{12}, region.chunk(1));
            assertArrayEquals(new byte[]{13}, region.chunk(2));
        }
    }

    @Test
    public void recoveryRequiresTheSameBaseAndPreservesJournalWritesAndDeletes() throws IOException {
        var migration = RegionCompression.prepare(job(MIGRATE));
        Files.move(migration.staged(), packed);
        var recovery = job(RECOVER);
        var verified = RegionCompression.prepare(recovery);
        try (var region = new PackedRegion(packed, true)) {
            region.append(0, null, false);
            region.append(1, new byte[]{42}, true);
        }
        assertFalse(recovery.install(verified));
        assertTrue(Files.exists(anvil));
        var retry = job(RECOVER);
        assertTrue(retry.install(RegionCompression.prepare(retry)));
        assertFalse(Files.exists(anvil));
        try (var region = new PackedRegion(packed, false)) {
            assertNull(region.chunk(0));
            assertArrayEquals(new byte[]{42}, region.chunk(1));
        }
    }

    @Test
    public void differingTerrainKeepsBothFiles() throws IOException {
        var migration = RegionCompression.prepare(job(MIGRATE));
        Files.move(migration.staged(), packed);
        writeChunk(1, 14);
        assertFalse(RegionCompression.prepare(job(RECOVER)).verified());
        assertTrue(Files.exists(anvil));
        try (var region = new PackedRegion(packed, false)) {
            assertArrayEquals(new byte[]{11}, region.chunk(0));
        }
    }

    @Test
    public void aSecondStorageInvalidatesAnInFlightHandoff() throws IOException {
        var job = job(MIGRATE);
        var verified = RegionCompression.prepare(job);
        RegionStorageGate other = (ignored, action) -> action.run();
        RegionCompression.register(folder, other);
        try {
            assertNull(job(MIGRATE));
        } finally {
            RegionCompression.unregister(folder, other);
        }
        assertFalse(job.install(verified));
        var retry = job(MIGRATE);
        assertTrue(retry.install(RegionCompression.prepare(retry)));
    }
}
