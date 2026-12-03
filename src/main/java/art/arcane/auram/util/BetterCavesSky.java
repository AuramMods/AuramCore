package art.arcane.auram.util;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.Supplier;

/** The installed Better Caves return hook can replace air at or below its chunk's liquid altitude. */
public final class BetterCavesSky {
    private static final boolean LOADED = ModList.get().isLoaded("bettercaves");
    private static final Access ACCESS = LOADED ? resolve() : null;

    private BetterCavesSky() {}

    public static boolean canRebuildAquifer() {
        return !LOADED || ACCESS != null;
    }

    public static Aquifer rebuildAquifer(Aquifer previous, Supplier<Aquifer> factory) {
        if (!LOADED) return factory.get();
        try {
            Object regions = ACCESS.provider().invoke(previous);
            Object operation = Proxy.newProxyInstance(ACCESS.operation().getClassLoader(),
                    new Class<?>[]{ACCESS.operation()}, (proxy, method, args) -> factory.get());
            return (Aquifer) (regions == null ? ACCESS.withoutRegions().invoke(null, operation)
                    : ACCESS.withRegions().invoke(null, regions, operation));
        } catch (InvocationTargetException exception) {
            if (exception.getCause() instanceof RuntimeException failure) throw failure;
            if (exception.getCause() instanceof Error failure) throw failure;
            throw new IllegalStateException("Better Caves aquifer initialization failed", exception.getCause());
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to build aquifer in the Better Caves context", exception);
        }
    }

    public static int liquidAltitude(Object aquifer, ChunkPos chunk) {
        if (!LOADED) return Integer.MIN_VALUE;
        if (ACCESS == null || !ACCESS.provider().getDeclaringClass().isInstance(aquifer)) return Integer.MAX_VALUE;
        try {
            Object regions = ACCESS.provider().invoke(aquifer);
            if (regions == null) return Integer.MIN_VALUE;
            // Use the same chunk entry as the original return hook, including its normal cache population.
            Object data = ACCESS.chunkData().invoke(regions, chunk);
            return data == null ? Integer.MAX_VALUE : (int) ACCESS.altitude().invoke(data);
        } catch (ReflectiveOperationException e) {
            return Integer.MAX_VALUE;
        }
    }

    private static Access resolve() {
        var mod = ModList.get().getModContainerById("bettercaves").orElseThrow();
        if (!mod.getModInfo().getVersion().toString().equals("1.20.1-Forge-2.0.7")) return null;
        try {
            Class<?> provider = Class.forName("com.yungnickyoung.minecraft.bettercaves.duck.ILiquidRegionsProvider");
            Method regions = provider.getMethod("bettercaves$getLiquidRegions");
            Method chunkData = regions.getReturnType().getMethod("getOrCreateLiquidBlocksForChunk", ChunkPos.class);
            String contextPackage = "com.yungnickyoung.minecraft.bettercaves.worldgen.context.";
            Class<?> context = Class.forName(contextPackage + "AquiferContext");
            Class<?> operation = Class.forName(contextPackage + "ScopedValue$CallableOp");
            return new Access(regions, chunkData, chunkData.getReturnType().getMethod("liquidAltitude"), operation,
                    context.getMethod("callWithoutRegions", operation), context.getMethod("call", regions.getReturnType(), operation));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private record Access(Method provider, Method chunkData, Method altitude, Class<?> operation,
                          Method withoutRegions, Method withRegions) {}
}
