package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.NoiseRouterCapabilities;
import art.arcane.auram.util.NoiseSliceRange;
import java.lang.invoke.MethodHandles;
import java.util.List;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(NoiseChunk.class)
public abstract class NoiseChunkSliceRangeMixin implements NoiseSliceRange {
    @Unique private static final MethodHandles.Lookup AURAM_SLICE_LOOKUP = MethodHandles.lookup();
    @Shadow @Final private int firstCellX;
    @Shadow @Final private int firstCellZ;
    @Shadow @Final int cellWidth;
    @Shadow @Final int cellCountXZ;
    @Shadow @Final List<NoiseChunk.NoiseInterpolator> interpolators;
    @Shadow @Final private DensityFunction.ContextProvider sliceFillingContextProvider;
    @Shadow private int cellStartBlockX;
    @Shadow private int cellStartBlockZ;
    @Shadow int arrayIndex;
    @Shadow int inCellX;
    @Shadow int inCellZ;
    @Shadow boolean interpolating;
    @Shadow long interpolationCounter;
    @Shadow long arrayInterpolationCounter;

    @Override
    public boolean auram$initializeSliceRange(RandomState state, int firstRow, int rows) {
        if (!((NoiseRouterCapabilities) (Object) state).auram$canLimitSliceRows(AURAM_SLICE_LOOKUP)) return false;
        if (interpolating) throw new IllegalStateException("Starting interpolation twice");
        interpolating = true;
        interpolationCounter = ((art.arcane.auram.util.NoiseChunkReuse) this).auram$hasRepositioned()
                ? interpolationCounter + 1 : 0L;
        var context = new SliceContext(index -> {
            var point = sliceFillingContextProvider.forIndex(firstRow + index);
            // CacheOnce indexes arrays by the current local index while the sampled Y is absolute.
            arrayIndex = index;
            return point;
        });
        double[] values = new double[rows];
        auram$fillRange(true, firstCellX, firstRow, context, values);
        auram$fillRange(false, firstCellX + 1, firstRow, context, values);
        cellStartBlockX = firstCellX * cellWidth;
        return true;
    }

    @Unique
    private void auram$fillRange(boolean first, int cellX, int firstRow, SliceContext context, double[] values) {
        // Match fillSlice's X/Z traversal and cache epochs, using a shorter
        // destination so the usual density functions evaluate only the wanted rows.
        cellStartBlockX = cellX * cellWidth;
        inCellX = 0;
        for (int z = 0; z <= cellCountXZ; z++) {
            cellStartBlockZ = (firstCellZ + z) * cellWidth;
            inCellZ = 0;
            ++arrayInterpolationCounter;
            for (var interpolator : interpolators) {
                var slices = (NoiseInterpolatorSliceAccess) interpolator;
                double[] target = (first ? slices.auram$slice0() : slices.auram$slice1())[z];
                interpolator.fillArray(values, context);
                System.arraycopy(values, 0, target, firstRow, values.length);
            }
        }
        ++arrayInterpolationCounter;
    }
}
