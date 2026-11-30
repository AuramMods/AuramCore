package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.Aquifer;

/** The picker installed by Tectonic 3.0.17, whose sea status is constant at and above sea level. */
public record TectonicFluidPicker(Aquifer.FluidPicker delegate, int seaLevel) implements Aquifer.FluidPicker {
    @Override
    public Aquifer.FluidStatus computeFluid(int x, int y, int z) {
        return delegate.computeFluid(x, y, z);
    }
}
