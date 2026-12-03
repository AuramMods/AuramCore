package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;

/**
 * A pooled chunk sampler maps its router once around this slot. Each owning chunk installs its own
 * structure beardifier before use. Its bounds are the vanilla Beardifier bounds, so mapped graphs
 * never fold a range from one chunk's structures into another chunk.
 */
public final class BeardifierSlot implements DensityFunctions.BeardifierOrMarker {
    private DensityFunctions.BeardifierOrMarker target;

    public BeardifierSlot(DensityFunctions.BeardifierOrMarker target) {
        this.target = target;
    }

    public DensityFunctions.BeardifierOrMarker target() {
        return target;
    }

    public void set(DensityFunctions.BeardifierOrMarker target) {
        this.target = target;
    }

    @Override
    public double compute(DensityFunction.FunctionContext context) {
        return target.compute(context);
    }

    @Override
    public void fillArray(double[] values, DensityFunction.ContextProvider provider) {
        target.fillArray(values, provider);
    }

    @Override
    public double minValue() {
        return Double.NEGATIVE_INFINITY;
    }

    @Override
    public double maxValue() {
        return Double.POSITIVE_INFINITY;
    }
}
