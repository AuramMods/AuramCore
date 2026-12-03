package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BeardifierSlot;
import art.arcane.auram.util.DensityCellMaximum;
import art.arcane.auram.util.DrySkyAquifer;
import art.arcane.auram.util.DrySkyCells;
import art.arcane.auram.util.DrySkyProbe;
import art.arcane.auram.util.EmptyBeardifier;
import art.arcane.auram.util.NoiseRouterCapabilities;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.lang.invoke.MethodHandles;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NoiseChunk.class)
abstract class DrySkyNoiseCellsMixin implements DrySkyCells {
    @Unique private static final MethodHandles.Lookup AURAM_BOUNDS_LOOKUP = MethodHandles.lookup();
    @Shadow @Final private Blender blender;
    @Shadow @Final private DensityFunctions.BeardifierOrMarker beardifier;
    @Shadow @Final private Aquifer aquifer;
    @Shadow @Final private int cellNoiseMinY;
    @Shadow @Final private int firstCellZ;
    @Shadow @Final int cellWidth;
    @Shadow @Final int cellHeight;
    @Shadow private int cellStartBlockX;
    @Shadow private int cellStartBlockY;
    @Shadow private int cellStartBlockZ;
    @Shadow int inCellX;
    @Shadow int inCellY;
    @Shadow int inCellZ;
    @Shadow long interpolationCounter;
    @Shadow long arrayInterpolationCounter;
    @Shadow int arrayIndex;

    @Shadow public abstract void selectCellYZ(int cellY, int cellZ);
    @Shadow public abstract void updateForX(int x, double t);
    @Shadow public abstract void updateForY(int y, double t);
    @Shadow public abstract void updateForZ(int z, double t);
    @Shadow protected abstract BlockState getInterpolatedState();

    @Unique private DensityCellMaximum auram$cellDensityMaximum;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseRouter;finalDensity()Lnet/minecraft/world/level/levelgen/DensityFunction;"))
    private DensityFunction auram$bindCellBound(DensityFunction density, @Local(argsOnly = true) RandomState random) {
        // A pooled sampler's slot changes owner, so its beardifier is checked again for each cell.
        if (aquifer instanceof DrySkyAquifer && blender == Blender.empty()
                && (EmptyBeardifier.isEmpty(beardifier) || beardifier instanceof BeardifierSlot)
                && ((NoiseRouterCapabilities) (Object) random).auram$canLimitSliceRows(AURAM_BOUNDS_LOOKUP)) {
            auram$cellDensityMaximum = DensityCellMaximum.fromMappedDensity(density, AURAM_BOUNDS_LOOKUP);
        }
        return density;
    }

    @Override
    public boolean auram$skipDryCell(int cellY, int cellZ) {
        if (auram$cellDensityMaximum == null || !EmptyBeardifier.isEmpty(beardifier)
                || !(auram$cellDensityMaximum.upperBound(cellY, cellZ) <= 0)) return false;
        int y = (cellNoiseMinY + cellY) * cellHeight;
        int z = (firstCellZ + cellZ) * cellWidth;
        if (!((DrySkyAquifer) aquifer).auram$skipDrySky(cellStartBlockX + cellWidth - 1, y, z + cellWidth - 1)) {
            return false;
        }

        int volume = cellHeight * cellWidth * cellWidth;
        if (DrySkyProbe.ENABLED) {
            DrySkyProbe.SKIPPED_CELLS.increment();
            DrySkyProbe.SKIPPED_CELL_SAMPLES.add(volume);
        }
        if (DrySkyProbe.VERIFY_CELLS) {
            auram$visitProvenAirCell(cellY, cellZ, y, z);
            return true;
        }
        // Match the successful selection and the final per-block cursor and epochs.
        cellStartBlockY = y;
        cellStartBlockZ = z;
        inCellY = 0;
        inCellX = cellWidth - 1;
        inCellZ = cellWidth - 1;
        arrayInterpolationCounter += 2;
        interpolationCounter += volume;
        arrayIndex = volume;
        return true;
    }

    @Unique
    private void auram$visitProvenAirCell(int cellY, int cellZ, int y, int z) {
        selectCellYZ(cellY, cellZ);
        int x = cellStartBlockX;
        for (int dy = cellHeight - 1; dy >= 0; --dy) {
            updateForY(y + dy, (double) dy / cellHeight);
            for (int dx = 0; dx < cellWidth; ++dx) {
                updateForX(x + dx, (double) dx / cellWidth);
                for (int dz = 0; dz < cellWidth; ++dz) {
                    updateForZ(z + dz, (double) dz / cellWidth);
                    if (getInterpolatedState() != Blocks.AIR.defaultBlockState()) {
                        throw new IllegalStateException("Dry-sky cell disagrees at " + (x + dx) + "," + (y + dy) + "," + (z + dz));
                    }
                }
            }
        }
    }
}
