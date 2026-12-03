package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BetterCavesSky;
import art.arcane.auram.util.DrySkyAquifer;
import art.arcane.auram.util.DrySkyProbe;
import art.arcane.auram.util.PreliminarySurfaceCacheBound;
import art.arcane.auram.util.TectonicFluidPicker;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.level.levelgen.Aquifer$NoiseBasedAquifer")
abstract class DrySkyAquiferMixin implements DrySkyAquifer {
    @Shadow @Final private NoiseChunk noiseChunk;
    @Shadow public abstract BlockState computeSubstance(DensityFunction.FunctionContext context, double density);
    @Unique private ChunkPos auram$skyChunk;
    @Unique private int auram$seaLevel;
    @Unique private int auram$dryFromY = Integer.MAX_VALUE;
    @Unique private boolean auram$skyBoundPending;
    @Unique private boolean auram$skyFlagPending;
    @Unique private int auram$lastX;
    @Unique private int auram$lastY;
    @Unique private int auram$lastZ;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$initSky(NoiseChunk noise, ChunkPos chunk, NoiseRouter router, PositionalRandomFactory random,
                               int minY, int height, Aquifer.FluidPicker fluids, CallbackInfo ci) {
        if (fluids instanceof TectonicFluidPicker tectonic && noise.getBlender() == Blender.empty()) {
            auram$skyChunk = chunk;
            auram$seaLevel = tectonic.seaLevel();
            auram$skyBoundPending = true;
        }
    }

    @Override
    public void auram$resetSky(ChunkPos chunk) {
        auram$skyFlagPending = false;
        if (auram$skyChunk == null) return;
        auram$skyChunk = chunk;
        auram$dryFromY = Integer.MAX_VALUE;
        auram$skyBoundPending = true;
    }

    @Override
    public boolean auram$skipDrySky(int x, int y, int z) {
        if (auram$skyBoundPending && y >= auram$seaLevel) {
            auram$skyBoundPending = false;
            auram$dryFromY = auram$computeSkyBound();
        }
        if (y < auram$dryFromY || auram$skyChunk == null
                || (x >> 4) != auram$skyChunk.x || (z >> 4) != auram$skyChunk.z) return false;
        auram$lastX = x;
        auram$lastY = y;
        auram$lastZ = z;
        auram$skyFlagPending = true;
        return true;
    }

    @Unique
    private int auram$computeSkyBound() {
        if (!((PreliminarySurfaceCacheBound) noiseChunk).auram$hasExactPreliminaryCache()) return Integer.MAX_VALUE;
        int maxSurface = Integer.MIN_VALUE;
        // The search takes two neighboring 16-block cells per axis after subtracting five.
        // Over this chunk the candidate cells therefore range from chunk-1 to chunk+1.
        // Centers use offsets 0..9; preliminarySurfaceLevel snaps them to quart coordinates.
        int firstX = auram$skyChunk.getMinBlockX() - 16;
        int firstZ = auram$skyChunk.getMinBlockZ() - 16;
        for (int dx = 0; dx <= 40; dx += 4) {
            if ((dx & 15) > 8) continue;
            for (int dz = 0; dz <= 40; dz += 4) {
                if ((dz & 15) > 8) continue;
                int surface = noiseChunk.preliminarySurfaceLevel(firstX + dx, firstZ + dz);
                // The vanilla no-surface sentinel also makes its first sample return the global status:
                // Integer.MAX_VALUE + 8 wraps below every valid aquifer center.
                if (surface != Integer.MAX_VALUE) maxSurface = Math.max(maxSurface, surface);
            }
        }
        int liquidAltitude = BetterCavesSky.liquidAltitude(this, auram$skyChunk);
        if (liquidAltitude == Integer.MAX_VALUE) return Integer.MAX_VALUE;

        // Every possible center must clear both the sea level and computeFluid's first-sample test
        // (centerY - 12 > surface + 8). The lowest possible center is floorDiv(y+1,12)*12 - 12.
        int requiredCenter = Math.max(auram$seaLevel, maxSurface + 21);
        int lowestDryY = (Math.floorDiv(requiredCenter + 11, 12) + 1) * 12 - 1;
        return Math.max(lowestDryY, liquidAltitude + 1);
    }

    @Inject(method = "computeSubstance", at = @At("HEAD"))
    private void auram$forgetDryFlag(DensityFunction.FunctionContext context, double density,
                                      CallbackInfoReturnable<BlockState> cir) {
        auram$skyFlagPending = false;
    }

    @Inject(method = "shouldScheduleFluidUpdate", at = @At("HEAD"))
    private void auram$resolveDryFlag(CallbackInfoReturnable<Boolean> cir) {
        if (!auram$skyFlagPending) return;
        // The caller normally never asks for the flag on ordinary air. If it does, run the exact
        // vanilla geometry calculation for this position. Equal fluid levels imply zero pressure,
        // so the original nonpositive density is interchangeable with zero for this evaluation.
        if (DrySkyProbe.ENABLED) DrySkyProbe.FLAG_REPLAYS.increment();
        BlockState state = computeSubstance(new DensityFunction.SinglePointContext(auram$lastX, auram$lastY, auram$lastZ), 0);
        if (DrySkyProbe.VERIFY && state != Blocks.AIR.defaultBlockState()) {
            throw new IllegalStateException("Aquifer flag replay did not resolve to air");
        }
    }
}
