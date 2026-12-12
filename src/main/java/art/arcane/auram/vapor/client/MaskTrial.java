package art.arcane.auram.vapor.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

final class MaskTrial {
    enum Mode {
        STOCK, PACKED, CACHED, OBSERVE_STOCK, OBSERVE_PACKED, OBSERVE_CACHED, PROOF;

        boolean packs() {
            return this != STOCK && this != OBSERVE_STOCK;
        }

        boolean incremental() {
            return this == CACHED || this == OBSERVE_CACHED || this == PROOF;
        }

        boolean observes() {
            return this == OBSERVE_STOCK || this == OBSERVE_PACKED || this == OBSERVE_CACHED || this == PROOF;
        }
    }

    private static final Path CONTROL = Path.of("bliss-vapor-input");
    private static long next;
    private static Mode value = Mode.STOCK;

    static synchronized Mode poll() {
        long now = System.nanoTime();
        if (now >= next) {
            boolean first = next == 0;
            next = now + 500_000_000L;
            try {
                Mode selected = Files.exists(CONTROL)
                        ? Mode.valueOf(Files.readString(CONTROL).trim().replace('-', '_').toUpperCase(Locale.ROOT))
                        : Mode.STOCK;
                if (first || value != selected) {
                    System.out.printf("QA_MASK_MODE epochMs=%d mode=%s%n", System.currentTimeMillis(), selected);
                }
                value = selected;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        return value;
    }
}
