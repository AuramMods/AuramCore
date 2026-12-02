package art.arcane.auram.util;

import java.util.function.IntFunction;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;

/** An optional range of interpolation rows for a single bounded terrain query. */
public interface NoiseSliceRange {
    boolean auram$initializeSliceRange(RandomState state, int firstRow, int rows);

    record SliceContext(IntFunction<DensityFunction.FunctionContext> original) implements DensityFunction.ContextProvider {
        @Override
        public DensityFunction.FunctionContext forIndex(int index) {
            return original.apply(index);
        }

        @Override
        public void fillAllDirectly(double[] values, DensityFunction function) {
            for (int i = 0; i < values.length; i++) {
                values[i] = function.compute(forIndex(i));
            }
        }
    }
}
