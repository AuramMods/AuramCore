package art.arcane.auram.util;

import art.arcane.auram.mixin.minecraft.NoiseInterpolatorSliceAccess;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;

import java.lang.invoke.MethodHandles;

@FunctionalInterface
public interface DensityCellMaximum {
    double upperBound(int cellY, int cellZ);

    static DensityCellMaximum fromMappedDensity(DensityFunction function, MethodHandles.Lookup lookup) {
        try {
            return compile(function, lookup);
        } catch (ReflectiveOperationException | LinkageError failure) {
            return null;
        }
    }

    private static DensityCellMaximum compile(DensityFunction function, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        if (function instanceof NoiseChunk.NoiseInterpolator interpolator) {
            var slices = (NoiseInterpolatorSliceAccess) interpolator;
            return (y, z) -> interpolatedMaximum(slices, y, z);
        }
        if (!VanillaDensity.isBuiltin(function)) return null;
        if (function instanceof DensityFunctions.HolderHolder holder) {
            return compile(holder.function().value(), lookup);
        }
        return switch (function.getClass().getSimpleName()) {
            case "Constant" -> {
                double value = function.maxValue();
                yield (y, z) -> value;
            }
            case "Ap2" -> binary(function, lookup);
            case "MulOrAdd" -> scaled(function, lookup);
            case "Mapped" -> mapped(function, lookup);
            default -> null;
        };
    }

    private static DensityCellMaximum binary(DensityFunction function, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        String type = kind(function, "type", "f_208397_", lookup);
        var first = compile(child(function, "argument1", "f_208398_", lookup), lookup);
        if (first == null) return null;
        // Vanilla's MIN shortcut always returns a value at or below the left input.
        if (type.equals("MIN")) return first;
        if (!type.equals("ADD")) return null;
        var second = compile(child(function, "argument2", "f_208399_", lookup), lookup);
        return second == null ? null : (y, z) -> Math.nextUp(first.upperBound(y, z) + second.upperBound(y, z));
    }

    private static DensityCellMaximum scaled(DensityFunction function, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        String type = kind(function, "specificType", "f_208746_", lookup);
        double argument = (double) field(function, "argument", "f_208750_", lookup);
        if (!Double.isFinite(argument)) return null;
        if (type.equals("MUL") && argument == 0) return (y, z) -> 0;
        var input = compile(child(function, "input", "f_208747_", lookup), lookup);
        if (input == null) return null;
        if (type.equals("ADD")) return (y, z) -> Math.nextUp(input.upperBound(y, z) + argument);
        if (type.equals("MUL") && argument > 0) return (y, z) -> Math.nextUp(input.upperBound(y, z) * argument);
        return null;
    }

    private static DensityCellMaximum mapped(DensityFunction function, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        if (!kind(function, "type", "f_208654_", lookup).equals("SQUEEZE")) return null;
        var input = compile(child(function, "input", "f_208655_", lookup), lookup);
        return input == null ? null : (y, z) -> {
            double u = Mth.clamp(input.upperBound(y, z), -1, 1);
            // Squeeze is monotonic on [-1, 1]. Round the polynomial outward.
            return Math.nextUp(u * 0.5 - u * u * u / 24) + 4 * Math.ulp(1.0);
        };
    }

    private static double interpolatedMaximum(NoiseInterpolatorSliceAccess slices, int y, int z) {
        double[][] a = slices.auram$slice0();
        double[][] b = slices.auram$slice1();
        double low = Math.min(Math.min(a[z][y], a[z][y+1]), Math.min(a[z+1][y], a[z+1][y+1]));
        low = Math.min(low, Math.min(Math.min(b[z][y], b[z][y+1]), Math.min(b[z+1][y], b[z+1][y+1])));
        double high = Math.max(Math.max(a[z][y], a[z][y+1]), Math.max(a[z+1][y], a[z+1][y+1]));
        high = Math.max(high, Math.max(Math.max(b[z][y], b[z][y+1]), Math.max(b[z+1][y], b[z+1][y+1])));
        double magnitude = Math.max(Math.abs(low), Math.abs(high));
        // Each of the three lerps uses a weight in [0,1]. Bound the accumulated
        // subtractions, multiplications and additions by rounding each stage outward.
        if (!Double.isFinite(magnitude) || magnitude >= Double.MAX_VALUE / 4) return Double.POSITIVE_INFINITY;
        return Math.nextUp(high + 32 * Math.ulp(magnitude));
    }

    private static DensityFunction child(DensityFunction function, String named, String srg, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        return (DensityFunction) field(function, named, srg, lookup);
    }

    private static String kind(DensityFunction function, String named, String srg, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        return ((Enum<?>) field(function, named, srg, lookup)).name();
    }

    private static Object field(DensityFunction function, String named, String srg, MethodHandles.Lookup lookup)
            throws ReflectiveOperationException {
        Class<?> node = function.getClass();
        java.lang.reflect.Field field;
        try {
            field = node.getDeclaredField(srg);
        } catch (NoSuchFieldException notSrg) {
            field = node.getDeclaredField(named);
        }
        try {
            return MethodHandles.privateLookupIn(node, lookup).unreflectGetter(field).invoke(function);
        } catch (Throwable failure) {
            throw new ReflectiveOperationException(failure);
        }
    }
}
