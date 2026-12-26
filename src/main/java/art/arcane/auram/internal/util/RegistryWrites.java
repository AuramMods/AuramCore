package art.arcane.auram.internal.util;

import java.util.function.Supplier;

public final class RegistryWrites {
    private RegistryWrites() {}

    // Forge's add callbacks can register into other registries in either order. One reentrant
    // monitor avoids lock inversion and also protects the shared MappedRegistry.KNOWN set.
    public static synchronized <T> T run(Supplier<T> write) {
        return write.get();
    }
}
