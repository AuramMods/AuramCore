package art.arcane.auram.util;

import net.minecraft.util.CubicSpline;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;

import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.IdentityHashMap;

public final class RouterInterning {
    public static final String TECTONIC_INVERT = "dev.worldgen.tectonic.worldgen.densityfunction.Invert";

    private final IdentityHashMap<DensityFunction, DensityFunction> representatives;

    private RouterInterning(IdentityHashMap<DensityFunction, DensityFunction> representatives) {
        this.representatives = representatives;
    }

    DensityFunction key(DensityFunction source) {
        return representatives.get(source);
    }

    public int sourceCount() {
        return representatives.size();
    }

    public static RouterInterning prepare(NoiseRouter router) {
        var collector = new Collector();
        try {
            for (var root : new DensityFunction[]{router.barrierNoise(), router.fluidLevelFloodednessNoise(),
                    router.fluidLevelSpreadNoise(), router.lavaNoise(), router.temperature(), router.vegetation(),
                    router.continents(), router.erosion(), router.depth(), router.ridges(),
                    router.initialDensityWithoutJaggedness(), router.finalDensity(), router.veinToggle(),
                    router.veinRidged(), router.veinGap()}) {
                if (!collector.collect(root)) return null;
            }
            return new RouterInterning(collector.representatives);
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return null;
        }
    }

    private static final class Collector {
        private final IdentityHashMap<DensityFunction, DensityFunction> representatives = new IdentityHashMap<>();
        private final HashMap<DensityFunction, DensityFunction> byValue = new HashMap<>();
        private final IdentityHashMap<CubicSpline<?, ?>, Boolean> splines = new IdentityHashMap<>();

        private boolean collect(DensityFunction function) throws ReflectiveOperationException {
            if (representatives.containsKey(function)) return representatives.get(function) != null;
            representatives.put(function, null);
            if (!collectChildren(function)) return false;
            representatives.put(function, byValue.computeIfAbsent(function, source -> source));
            return true;
        }

        private boolean collectChildren(DensityFunction function) throws ReflectiveOperationException {
            if (function instanceof DensityFunctions.HolderHolder holder) return collect(holder.function().value());
            if (function instanceof DensityFunctions.Spline spline) return collectSpline(spline.spline());
            var type = function.getClass();
            if (type == BlendedNoise.class) return true;
            if (type.getName().equals(TECTONIC_INVERT)) {
                return collect((DensityFunction) type.getMethod("input").invoke(function));
            }
            if (!VanillaDensity.isBuiltin(function)) return false;
            for (var field : type.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) || !DensityFunction.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                if (!field.trySetAccessible() || !collect((DensityFunction) field.get(function))) return false;
            }
            return true;
        }

        private boolean collectSpline(CubicSpline<?, ?> spline) throws ReflectiveOperationException {
            var cached = splines.putIfAbsent(spline, false);
            if (cached != null) return cached;
            if (spline instanceof CubicSpline.Multipoint<?, ?> point) {
                if (!(point.coordinate() instanceof DensityFunctions.Spline.Coordinate coordinate)
                        || !collect(coordinate.function().value())) return false;
                for (var child : point.values()) if (!collectSpline(child)) return false;
            } else if (!(spline instanceof CubicSpline.Constant<?, ?>)) {
                return false;
            }
            splines.put(spline, true);
            return true;
        }
    }
}
