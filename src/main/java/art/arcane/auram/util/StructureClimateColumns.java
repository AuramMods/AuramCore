package art.arcane.auram.util;

import net.minecraft.core.QuartPos;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.IdentityHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

/** A sampler view for one chunk's structure-biome scan. Each field caches only proven horizontal terms. */
public final class StructureClimateColumns {
    private StructureClimateColumns() {}

    public static Climate.Sampler forChunk(RandomState state, ChunkPos chunk) {
        var original = state.sampler();
        var capabilities = (NoiseRouterCapabilities) (Object) state;
        int mask = capabilities.auram$horizontalClimateMask();
        var depth = capabilities.auram$structureClimateDepth();
        if (mask == 0 && !depth.cached()) return original;
        return new Climate.Sampler(
                field(original.temperature(), mask, 0, chunk), field(original.humidity(), mask, 1, chunk),
                field(original.continentalness(), mask, 2, chunk), field(original.erosion(), mask, 3, chunk),
                depth.bind(chunk), field(original.weirdness(), mask, 5, chunk),
                original.spawnTarget());
    }

    private static DensityFunction field(DensityFunction original, int mask, int field, ChunkPos chunk) {
        return (mask & (1 << field)) == 0 ? original : new HorizontalField(original, chunk);
    }

    public static final class DepthPlan {
        private final boolean cached;
        private final BiFunction<DepthBinding, ChunkPos, DensityFunction> factory;

        private DepthPlan(boolean cached, BiFunction<DepthBinding, ChunkPos, DensityFunction> factory) {
            this.cached = cached;
            this.factory = factory;
        }

        boolean cached() { return cached; }

        static DepthPlan original(DensityFunction original) {
            return new DepthPlan(false, (bindings, chunk) -> original);
        }

        static DepthPlan horizontal(DensityFunction original) {
            return new DepthPlan(true, (bindings, chunk) -> new HorizontalField(original, chunk));
        }

        static DepthPlan combine(DensityFunction original,
                Function<DensityFunction[], ToDoubleFunction<DensityFunction.FunctionContext>> fold, DepthPlan... inputs) {
            return new DepthPlan(true, (bindings, chunk) -> {
                DensityFunction[] bound = new DensityFunction[inputs.length];
                for (int index = 0; index < inputs.length; index++) bound[index] = bindings.bind(inputs[index], chunk);
                return new DepthField(original, fold.apply(bound));
            });
        }

        private DensityFunction bind(ChunkPos chunk) {
            return cached ? new DepthBinding().bind(this, chunk) : factory.apply(null, chunk);
        }
    }

    private static final class DepthBinding {
        private final IdentityHashMap<DepthPlan, DensityFunction> values = new IdentityHashMap<>();

        private DensityFunction bind(DepthPlan plan, ChunkPos chunk) {
            var bound = values.get(plan);
            if (bound != null) return bound;
            bound = plan.factory.apply(this, chunk);
            values.put(plan, bound);
            return bound;
        }
    }

    private record DepthField(DensityFunction original, ToDoubleFunction<FunctionContext> calculator)
            implements DensityFunction.SimpleFunction {
        @Override public double compute(FunctionContext context) { return calculator.applyAsDouble(context); }
        @Override public double minValue() { return original.minValue(); }
        @Override public double maxValue() { return original.maxValue(); }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return original.codec(); }
    }

    private static final class HorizontalField implements DensityFunction.SimpleFunction {
        private final DensityFunction original;
        private final int minQuartX, minQuartZ;
        private final double[] values = new double[32];
        private int visited;

        private HorizontalField(DensityFunction original, ChunkPos chunk) {
            this.original = original;
            minQuartX = QuartPos.fromSection(chunk.x);
            minQuartZ = QuartPos.fromSection(chunk.z);
        }

        @Override
        public double compute(FunctionContext context) {
            if (!(context instanceof DensityFunction.SinglePointContext)) return original.compute(context);
            int offsetX = QuartPos.fromBlock(context.blockX()) - minQuartX;
            int offsetZ = QuartPos.fromBlock(context.blockZ()) - minQuartZ;
            if (((offsetX | offsetZ) & ~3) != 0 || ((context.blockX() | context.blockZ()) & 3) != 0) {
                return original.compute(context);
            }
            int index = offsetX + 4 * offsetZ + (context.blockY() < 0 ? 16 : 0);
            int bit = 1 << index;
            if ((visited & bit) == 0) {
                values[index] = original.compute(context);
                visited |= bit;
            }
            return values[index];
        }

        @Override public double minValue() { return original.minValue(); }
        @Override public double maxValue() { return original.maxValue(); }
        @Override public KeyDispatchDataCodec<? extends DensityFunction> codec() { return original.codec(); }
    }
}
