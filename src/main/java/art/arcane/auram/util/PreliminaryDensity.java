package art.arcane.auram.util;

import art.arcane.auram.mixin.minecraft.NoiseYScaleAccess;
import art.arcane.auram.mixin.minecraft.ShiftedNoiseYScaleAccess;
import net.minecraft.util.CubicSpline;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Set;

/** Certifies the unblended preliminary graph before sharing its integer heights. */
public final class PreliminaryDensity {
    private enum Axes { HORIZONTAL, VERTICAL, UNSUPPORTED }

    private final MethodHandles.Lookup lookup;
    private enum SliceMode { NONE, ARRAY, FLAT_INPUT }

    private final SliceMode sliceMode;
    private PreliminaryDensity flatInputs;
    private final IdentityHashMap<DensityFunction, Axes> known = new IdentityHashMap<>();

    private PreliminaryDensity(MethodHandles.Lookup lookup) {
        this(lookup, SliceMode.NONE);
    }

    private PreliminaryDensity(MethodHandles.Lookup lookup, SliceMode sliceMode) {
        this.lookup = lookup;
        this.sliceMode = sliceMode;
    }

    public static boolean canShare(DensityFunction function, MethodHandles.Lookup lookup) {
        try {
            return new PreliminaryDensity(lookup).axes(function) != Axes.UNSUPPORTED;
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return false;
        }
    }

    public static int horizontalClimateMask(Climate.Sampler sampler, MethodHandles.Lookup lookup) {
        var graph = new PreliminaryDensity(lookup);
        var functions = new DensityFunction[]{sampler.temperature(), sampler.humidity(), sampler.continentalness(),
                sampler.erosion(), sampler.depth(), sampler.weirdness()};
        int mask = 0;
        try {
            for (int field = 0; field < functions.length; field++) {
                if (graph.axes(functions[field]) == Axes.HORIZONTAL) mask |= 1 << field;
            }
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return 0;
        }
        return mask;
    }

    public static StructureClimateColumns.DepthPlan columnDepthPlan(DensityFunction depth, MethodHandles.Lookup lookup) {
        try {
            return new PreliminaryDensity(lookup).planDepth(depth, new IdentityHashMap<>());
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return StructureClimateColumns.DepthPlan.original(depth);
        }
    }

    private StructureClimateColumns.DepthPlan planDepth(DensityFunction function,
            IdentityHashMap<DensityFunction, StructureClimateColumns.DepthPlan> plans) throws ReflectiveOperationException {
        var knownPlan = plans.get(function);
        if (knownPlan != null) return knownPlan;
        var original = StructureClimateColumns.DepthPlan.original(function);
        plans.put(function, original);
        var plan = depthNode(function, original, plans);
        plans.put(function, plan);
        return plan;
    }

    private StructureClimateColumns.DepthPlan depthNode(DensityFunction function, StructureClimateColumns.DepthPlan original,
            IdentityHashMap<DensityFunction, StructureClimateColumns.DepthPlan> plans) throws ReflectiveOperationException {
        if (!VanillaDensity.isBuiltin(function)) return original;
        if (function.getClass().getSimpleName().equals("Constant")) return original;
        if (axes(function) == Axes.HORIZONTAL) return StructureClimateColumns.DepthPlan.horizontal(function);
        return switch (function.getClass().getSimpleName()) {
            case "RangeChoice" -> {
                var input = planDepth(child(function, "input", "f_208823_"), plans);
                var in = planDepth(child(function, "whenInRange", "f_208826_"), plans);
                var out = planDepth(child(function, "whenOutOfRange", "f_208827_"), plans);
                double min = (double) read(function, "minInclusive", "f_208824_");
                double max = (double) read(function, "maxExclusive", "f_208825_");
                yield input.cached() || in.cached() || out.cached()
                        ? StructureClimateColumns.DepthPlan.combine(function, inputs -> context -> {
                            double value = inputs[0].compute(context);
                            return (value >= min && value < max ? inputs[1] : inputs[2]).compute(context);
                        }, input, in, out) : original;
            }
            case "Clamp" -> {
                var input = planDepth(child(function, "input", "f_208584_"), plans);
                yield input.cached() ? StructureClimateColumns.DepthPlan.combine(function,
                        inputs -> context -> Mth.clamp(inputs[0].compute(context), function.minValue(), function.maxValue()), input)
                        : original;
            }
            case "MulOrAdd" -> {
                if (!kind(function, "specificType", "f_208746_").equals("ADD")) yield original;
                var input = planDepth(child(function, "input", "f_208747_"), plans);
                double argument = (double) read(function, "argument", "f_208750_");
                yield input.cached() ? StructureClimateColumns.DepthPlan.combine(function,
                        inputs -> context -> inputs[0].compute(context) + argument, input) : original;
            }
            case "Ap2" -> {
                if (!kind(function, "type", "f_208397_").equals("ADD")) yield original;
                var first = planDepth(child(function, "argument1", "f_208398_"), plans);
                var second = planDepth(child(function, "argument2", "f_208399_"), plans);
                yield first.cached() || second.cached() ? StructureClimateColumns.DepthPlan.combine(function,
                        inputs -> context -> inputs[0].compute(context) + inputs[1].compute(context), first, second) : original;
            }
            default -> original;
        };
    }

    public static DensityFunction[] monotonicColumnTerms(DensityFunction function, MethodHandles.Lookup lookup) {
        try {
            var graph = new PreliminaryDensity(lookup);
            var horizontal = new LinkedHashSet<DensityFunction>();
            double bound = graph.monotonicBound(function, horizontal);
            return Double.isFinite(bound) ? horizontal.toArray(DensityFunction[]::new) : null;
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return null;
        }
    }

    private double monotonicBound(DensityFunction function, Set<DensityFunction> horizontal)
            throws ReflectiveOperationException {
        Axes axis = axes(function);
        if (axis == Axes.UNSUPPORTED) return Double.NaN;
        if (axis == Axes.HORIZONTAL) {
            horizontal.add(function);
            return PreliminarySurfaceSearch.COLUMN_TERM_LIMIT;
        }
        if (function instanceof DensityFunctions.HolderHolder holder) {
            return monotonicBound(holder.function().value(), horizontal);
        }
        if (function instanceof DensityFunctions.MarkerOrMarked marker) {
            return monotonicBound(marker.wrapped(), horizontal);
        }

        double bound = switch (function.getClass().getSimpleName()) {
            case "YClampedGradient" -> {
                int fromY = (int) read(function, "fromY", "f_208481_");
                int toY = (int) read(function, "toY", "f_208482_");
                yield fromY == toY ? Double.NaN
                        : Math.max(Math.abs(function.minValue()), Math.abs(function.maxValue()));
            }
            case "Clamp" -> {
                double child = monotonicBound(child(function, "input", "f_208584_"), horizontal);
                yield Double.isFinite(child) && function.minValue() <= function.maxValue()
                        ? Math.max(Math.abs(function.minValue()), Math.abs(function.maxValue())) : Double.NaN;
            }
            case "Mapped" -> {
                String type = kind(function, "type", "f_208654_");
                yield type.equals("HALF_NEGATIVE") || type.equals("QUARTER_NEGATIVE")
                        ? monotonicBound(child(function, "input", "f_208655_"), horizontal) : Double.NaN;
            }
            case "Ap2" -> {
                String type = kind(function, "type", "f_208397_");
                var first = child(function, "argument1", "f_208398_");
                var second = child(function, "argument2", "f_208399_");
                // A fixed term may reverse the direction, so the search checks both ends.
                // Two independent varying terms could create an interior maximum.
                yield axes(first) == Axes.VERTICAL && axes(second) == Axes.VERTICAL ? Double.NaN
                        : combineBounds(type, monotonicBound(first, horizontal), monotonicBound(second, horizontal));
            }
            case "MulOrAdd" -> combineBounds(kind(function, "specificType", "f_208746_"),
                    monotonicBound(child(function, "input", "f_208747_"), horizontal),
                    Math.abs((double) read(function, "argument", "f_208750_")));
            default -> Double.NaN;
        };
        // Leave finite arithmetic ample headroom, including gradient interpolation.
        return bound <= 1.0e100 ? bound : Double.NaN;
    }

    private static double combineBounds(String type, double first, double second) {
        return switch (type) {
            case "ADD" -> Math.nextUp(first + second);
            case "MUL" -> Math.nextUp(first * second);
            default -> Double.NaN;
        };
    }

    private DensityFunction child(DensityFunction function, String named, String srg) throws ReflectiveOperationException {
        return (DensityFunction) read(function, named, srg);
    }

    private String kind(DensityFunction function, String named, String srg) throws ReflectiveOperationException {
        return ((Enum<?>) read(function, named, srg)).name();
    }

    private Object read(DensityFunction function, String named, String srg) throws ReflectiveOperationException {
        Class<?> type = function.getClass();
        Field field;
        try {
            field = type.getDeclaredField(srg);
        } catch (NoSuchFieldException notSrg) {
            field = type.getDeclaredField(named);
        }
        return read(function, field);
    }

    public static boolean canShareClimate(NoiseRouter router, MethodHandles.Lookup lookup) {
        try {
            var graph = new PreliminaryDensity(lookup);
            return graph.axes(router.temperature()) != Axes.UNSUPPORTED
                    && graph.axes(router.vegetation()) != Axes.UNSUPPORTED
                    && graph.axes(router.continents()) != Axes.UNSUPPORTED
                    && graph.axes(router.erosion()) != Axes.UNSUPPORTED
                    && graph.axes(router.depth()) != Axes.UNSUPPORTED
                    && graph.axes(router.ridges()) != Axes.UNSUPPORTED;
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return false;
        }
    }

    public static boolean canLimitSliceRows(NoiseRouter router, MethodHandles.Lookup lookup) {
        try {
            var graph = new PreliminaryDensity(lookup, SliceMode.ARRAY);
            // NoiseChunk maps the entire router, including functions used later
            // by biome, aquifer, and material rules. Any interpolation marker
            // it installs must respect the length of the supplied array.
            for (DensityFunction function : new DensityFunction[]{
                    router.barrierNoise(), router.fluidLevelFloodednessNoise(), router.fluidLevelSpreadNoise(),
                    router.lavaNoise(), router.temperature(), router.vegetation(), router.continents(),
                    router.erosion(), router.depth(), router.ridges(), router.initialDensityWithoutJaggedness(),
                    router.finalDensity(), router.veinToggle(), router.veinRidged(), router.veinGap()}) {
                if (graph.axes(function) == Axes.UNSUPPORTED) return false;
            }
            return true;
        } catch (ReflectiveOperationException | LinkageError | SecurityException exception) {
            return false;
        }
    }

    private Axes axes(DensityFunction function) throws ReflectiveOperationException {
        if (function == null) return Axes.UNSUPPORTED;
        Axes cached = known.get(function);
        if (cached != null) return cached;
        known.put(function, Axes.UNSUPPORTED);
        Axes result = classify(function);
        known.put(function, result);
        return result;
    }

    private Axes classify(DensityFunction function) throws ReflectiveOperationException {
        if (function.getClass() == BlendedNoise.class) return Axes.VERTICAL;
        if (!VanillaDensity.isBuiltin(function)) {
            if (sliceMode != SliceMode.NONE && function.getClass().getName().equals("dev.worldgen.tectonic.worldgen.densityfunction.Invert")) {
                // Tectonic's unary transform fills its child array, then
                // transforms precisely those rows. Its child still needs checking.
                return axes((DensityFunction) function.getClass().getMethod("input").invoke(function));
            }
            return Axes.UNSUPPORTED;
        }
        if (function instanceof DensityFunctions.HolderHolder holder) return axes(holder.function().value());
        if (function instanceof DensityFunctions.Spline spline) return splineAxes(spline.spline());
        if (function instanceof DensityFunctions.MarkerOrMarked marker) {
            String type = ((Enum<?>) marker.type()).name();
            if (sliceMode == SliceMode.ARRAY && type.equals("FlatCache")) {
                // A one-cell TerrainCell's four corners use the eager Y=0
                // values. Check those inputs separately so vertical children
                // may qualify without allowing unknown or deferred fillers.
                if (flatInputs == null) flatInputs = new PreliminaryDensity(lookup, SliceMode.FLAT_INPUT);
                return flatInputs.axes(marker.wrapped()) == Axes.UNSUPPORTED ? Axes.UNSUPPORTED : Axes.HORIZONTAL;
            }
            if (sliceMode == SliceMode.FLAT_INPUT &&
                    (type.equals("Interpolated") || type.equals("CacheAllInCell"))) return Axes.UNSUPPORTED;
            Axes child = axes(marker.wrapped());
            return switch (type) {
                case "Cache2D", "FlatCache" ->
                        sliceMode == SliceMode.FLAT_INPUT || child == Axes.HORIZONTAL ? child : Axes.UNSUPPORTED;
                case "Interpolated", "CacheOnce", "CacheAllInCell" -> child;
                default -> Axes.UNSUPPORTED;
            };
        }
        String name = function.getClass().getSimpleName();
        Axes own = switch (name) {
            case "Constant", "ShiftA", "ShiftB", "EndIslandDensityFunction", "BlendOffset", "BlendAlpha",
                 "Ap2", "MulOrAdd", "Mapped", "Clamp", "RangeChoice", "BlendDensity" -> Axes.HORIZONTAL;
            case "Noise" -> axesOfScale(((NoiseYScaleAccess) function).auram$yScale());
            case "ShiftedNoise" -> axesOfScale(((ShiftedNoiseYScaleAccess) function).auram$yScale());
            case "Shift", "YClampedGradient", "WeirdScaledSampler" -> Axes.VERTICAL;
            default -> Axes.UNSUPPORTED;
        };
        if (own == Axes.UNSUPPORTED) return own;
        // Runtime records retain their source component names while Forge remaps
        // the accessors. Use the real fields for all child and noise references.
        for (Field field : function.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (DensityFunction.class.isAssignableFrom(field.getType())) {
                own = merge(own, axes((DensityFunction) read(function, field)));
            } else if (field.getType() == DensityFunction.NoiseHolder.class) {
                var noise = ((DensityFunction.NoiseHolder) read(function, field)).noise();
                if (noise != null && noise.getClass() != NormalNoise.class) return Axes.UNSUPPORTED;
            }
        }
        return own;
    }

    private Axes splineAxes(CubicSpline<?, ?> spline) throws ReflectiveOperationException {
        if (spline instanceof CubicSpline.Constant<?, ?>) return Axes.HORIZONTAL;
        if (!(spline instanceof CubicSpline.Multipoint<?, ?> points)
                || !(points.coordinate() instanceof DensityFunctions.Spline.Coordinate coordinate)) {
            return Axes.UNSUPPORTED;
        }
        Axes result = axes(coordinate.function().value());
        for (CubicSpline<?, ?> value : points.values()) result = merge(result, splineAxes(value));
        return result;
    }

    private static Axes axesOfScale(double scale) {
        return scale == 0.0 ? Axes.HORIZONTAL : Axes.VERTICAL;
    }

    private Object read(DensityFunction function, Field field) throws ReflectiveOperationException {
        var access = MethodHandles.privateLookupIn(function.getClass(), lookup).unreflectGetter(field);
        try {
            return access.invoke(function);
        } catch (Throwable failure) {
            throw new ReflectiveOperationException(failure);
        }
    }

    private static Axes merge(Axes first, Axes second) {
        return first.ordinal() >= second.ordinal() ? first : second;
    }
}
