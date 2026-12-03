package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;

import java.util.IdentityHashMap;
import java.util.function.Function;

/** Shares only transformed DAG branches inside one NoiseChunk mapping pass. */
public final class NoiseMappingScope {
    private static final int LIMIT=4096;
    private NoiseMappingScope() { }

    public static NoiseRouter map(NoiseRouter router,DensityFunction.Visitor visitor) {
        return map(router, visitor, null);
    }
    public static NoiseRouter map(NoiseRouter router, DensityFunction.Visitor visitor, RouterInterning interning) {
        return scoped(visitor, router::mapAll, interning);
    }
    public static DensityFunction map(DensityFunction function,DensityFunction.Visitor visitor) {
        return scoped(visitor,function::mapAll, null);
    }
    private static <T> T scoped(DensityFunction.Visitor visitor,Function<DensityFunction.Visitor,T> action,
                                RouterInterning interning) {
        Frame frame=new Frame(visitor, interning);
        try { return action.apply(frame); }
        finally {
            // A custom density function could retain its visitor. It must not
            // keep this mapping pass's inputs/results or reuse its memoization.
            frame.active=false;
            frame.mapped.clear();
        }
    }

    public static DensityFunction shared(DensityFunction function,DensityFunction.Visitor visitor) {
        // Only the scoped wrapping visitor can memoize vanilla function nodes.
        // NoiseChunk owns every mapped result in this short scope.
        if (!(visitor instanceof Frame frame) || !frame.active) return function.mapAll(visitor);
        DensityFunction key = frame.interning == null
                ? (VanillaDensity.isBuiltin(function) ? function : null) : frame.interning.key(function);
        if (key == null) return function.mapAll(visitor);
        DensityFunction cached=frame.mapped.get(key);
        if(cached!=null) return cached;
        DensityFunction result = frame.interning != null && function instanceof DensityFunctions.MarkerOrMarked marker
                ? mapMarker(marker, visitor) : function.mapAll(visitor);
        if(frame.mapped.size()<LIMIT) frame.mapped.put(key,result);
        return result;
    }

    public static DensityFunction canonicalChild(DensityFunction function, DensityFunction.Visitor visitor) {
        return visitor instanceof Frame frame && frame.interning != null
                ? shared(function, visitor) : function.mapAll(visitor);
    }

    private static DensityFunction mapMarker(DensityFunctions.MarkerOrMarked marker, DensityFunction.Visitor visitor) {
        DensityFunction child = shared(marker.wrapped(), visitor);
        return visitor.apply(switch (((Enum<?>) marker.type()).name()) {
            case "Interpolated" -> DensityFunctions.interpolated(child);
            case "FlatCache" -> DensityFunctions.flatCache(child);
            case "Cache2D" -> DensityFunctions.cache2d(child);
            case "CacheOnce" -> DensityFunctions.cacheOnce(child);
            case "CacheAllInCell" -> DensityFunctions.cacheAllInCell(child);
            default -> throw new IllegalStateException("Unknown density marker " + marker.type());
        });
    }

    public static DensityFunction rememberedWrapper(DensityFunction source, DensityFunction.Visitor visitor) {
        return visitor instanceof Frame frame && frame.active && frame.interning == null
                && frame.reuseWrappers && VanillaDensity.isBuiltin(source)
                ? frame.mapped.get(source) : null;
    }

    public static DensityFunction rememberWrapper(DensityFunction source, DensityFunction.Visitor visitor,
                                                  DensityFunction result) {
        if (visitor instanceof Frame frame && frame.active && frame.interning == null
                && frame.reuseWrappers && VanillaDensity.isBuiltin(source)
                && frame.mapped.size() < LIMIT) {
            frame.mapped.put(source, result);
        }
        return result;
    }

    private static final class Frame implements DensityFunction.Visitor {
        final DensityFunction.Visitor visitor;
        final IdentityHashMap<DensityFunction,DensityFunction> mapped=new IdentityHashMap<>(256);
        final RouterInterning interning;
        final boolean reuseWrappers = WorldgenToggles.reuseRouterWrappers;
        boolean active=true;
        Frame(DensityFunction.Visitor visitor, RouterInterning interning) {
            this.visitor = visitor;
            this.interning = interning;
        }
        @Override public DensityFunction apply(DensityFunction function) { return visitor.apply(function); }
        @Override public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder noise) { return visitor.visitNoise(noise); }
    }
}
