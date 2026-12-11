package art.arcane.auram.storage;

import java.io.IOException;

public interface RegionStorageGate {
    @FunctionalInterface
    interface WhileClosed {
        boolean run() throws IOException;
    }

    boolean auram$withRegionClosed(RegionCompression.Job job, WhileClosed action) throws IOException;
}
