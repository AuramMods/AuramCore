package art.arcane.auram.storage;

import java.io.IOException;
import java.nio.file.Path;

public interface RegionStorageGate {
    boolean auram$publish(RegionCompression.Job job, Path staged) throws IOException;
}
