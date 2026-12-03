package art.arcane.auram.map.client;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

public final class FtbDimensionVisits {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String VISIT_MARKER = "auram.visited";
    private static final Pattern REGION_ARCHIVE = Pattern.compile("[0-9A-F]{5,8}-[0-9A-F]{5,8}\\.zip");

    private FtbDimensionVisits() {}

    public static void record(Path dimensionDirectory) {
        try {
            Files.createDirectories(dimensionDirectory);
            Files.createFile(dimensionDirectory.resolve(VISIT_MARKER));
        } catch (FileAlreadyExistsException ignored) {
        } catch (IOException e) {
            LOGGER.warn("Couldn't record FTB Chunks dimension visit in {}", dimensionDirectory, e);
        }
    }

    public static boolean hasVisited(Path dimensionDirectory) {
        if (Files.isRegularFile(dimensionDirectory.resolve(VISIT_MARKER))) return true;

        return hasSavedTerrain(dimensionDirectory);
    }

    /** FTB writes region archives only for modified terrain chunks, not claim or waypoint metadata. */
    private static boolean hasSavedTerrain(Path dimensionDirectory) {
        try (var files = Files.newDirectoryStream(dimensionDirectory, FtbDimensionVisits::isRegionArchive)) {
            for (Path archive : files) {
                if (hasMappedChunk(archive)) return true;
            }
            return false;
        } catch (NoSuchFileException ignored) {
            return false;
        } catch (IOException | DirectoryIteratorException e) {
            LOGGER.warn("Couldn't read FTB Chunks map history in {}", dimensionDirectory, e);
            return false;
        }
    }

    private static boolean isRegionArchive(Path path) {
        return REGION_ARCHIVE.matcher(path.getFileName().toString()).matches() && Files.isRegularFile(path);
    }

    private static boolean hasMappedChunk(Path archive) throws IOException {
        try (var zip = new ZipFile(archive.toFile())) {
            var entry = zip.getEntry("chunks.dat");
            if (entry == null) return false;
            try (var chunks = new DataInputStream(zip.getInputStream(entry))) {
                chunks.readUnsignedByte();
                int format = chunks.readUnsignedByte();
                if (format > 3) return false;
                int count = chunks.readUnsignedShort();
                for (int chunk = 0; chunk < count; chunk++) {
                    if (format >= 2) chunks.readUnsignedByte();
                    chunks.readUnsignedShort();
                    if (chunks.readLong() > 0) return true;
                }
                return false;
            }
        } catch (ZipException | EOFException | NoSuchFileException ignored) {
            return false;
        }
    }
}
