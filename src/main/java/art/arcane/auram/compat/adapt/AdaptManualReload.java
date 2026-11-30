package art.arcane.auram.compat.adapt;

import java.io.File;
import java.util.List;

public interface AdaptManualReload {
    record Result(int applied, List<File> rejected) {}

    Result auram$reloadConfigFiles();
}
