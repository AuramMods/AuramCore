package art.arcane.auram.map.client;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FtbDimensionVisitsTest {
    @Rule public TemporaryFolder world = new TemporaryFolder();

    @Test
    public void claimAndWaypointMetadataDoNotCountAsVisits() throws Exception {
        var dimension = world.newFolder("minecraft_the_end").toPath();
        Files.createFile(dimension.resolve("dimension.regions"));
        Files.createFile(dimension.resolve("waypoints.json"));
        Files.createFile(dimension.resolve("map-backup.zip"));
        Files.createDirectory(dimension.resolve("0EA60-0EA60.zip"));
        Files.createFile(dimension.resolve("0EA60-0EA61.zip"));
        writeRegion(dimension.resolve("0EA60-0EA62.zip"), 3, 0);

        assertFalse(FtbDimensionVisits.hasVisited(dimension));
    }

    @Test
    public void savedFtbTerrainCountsWithoutANewVisit() throws Exception {
        var dimension = world.newFolder("minecraft_the_nether").toPath();
        writeRegion(dimension.resolve("0EA60-0EA61.zip"), 3, 1);

        assertTrue(FtbDimensionVisits.hasVisited(dimension));
    }

    @Test
    public void visitsPersistWithoutTerrainAndOnlyInTheCurrentWorld() throws Exception {
        var dimension = world.newFolder("first_world").toPath().resolve("minecraft_the_end");
        var sameDimensionInOtherWorld = world.newFolder("second_world").toPath().resolve("minecraft_the_end");
        assertFalse(FtbDimensionVisits.hasVisited(dimension));

        FtbDimensionVisits.record(dimension);
        FtbDimensionVisits.record(dimension);

        assertTrue(FtbDimensionVisits.hasVisited(dimension));
        assertFalse(FtbDimensionVisits.hasVisited(sameDimensionInOtherWorld));
    }

    @Test
    public void readsOlderSavedTerrainWithoutPerChunkFormatByte() throws Exception {
        var dimension = world.newFolder("minecraft_the_nether").toPath();
        writeRegion(dimension.resolve("0EA60-0EA61.zip"), 1, 1);

        assertTrue(FtbDimensionVisits.hasVisited(dimension));
    }

    private static void writeRegion(Path file, int format, long modified) throws IOException {
        try (var archive = new ZipOutputStream(Files.newOutputStream(file))) {
            archive.putNextEntry(new ZipEntry("chunks.dat"));
            var chunks = new DataOutputStream(archive);
            chunks.writeByte(0);
            chunks.writeByte(format);
            chunks.writeShort(1);
            if (format >= 2) chunks.writeByte(1);
            chunks.writeByte(0);
            chunks.writeByte(0);
            chunks.writeLong(modified);
        }
    }
}
