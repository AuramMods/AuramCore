package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.NoiseRouterCapabilities;
import art.arcane.auram.util.PreliminaryDensity;
import art.arcane.auram.util.PreliminarySurfaceCache;
import art.arcane.auram.util.PreliminarySurfaceCacheAccess;
import art.arcane.auram.util.RouterInterning;
import art.arcane.auram.util.StructureClimateColumns;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.lang.invoke.MethodHandles;

@Mixin(RandomState.class)
public abstract class RandomStateSurfaceCacheMixin implements PreliminarySurfaceCacheAccess, NoiseRouterCapabilities {
    @Unique private volatile boolean auram$interningInitialized;
    @Unique private RouterInterning auram$interning;

    @Override
    public RouterInterning auram$routerInterning() {
        if (!auram$interningInitialized) auram$initializeInterning();
        return auram$interning;
    }

    @Unique
    private synchronized void auram$initializeInterning() {
        if (auram$interningInitialized) return;
        auram$interning = RouterInterning.prepare(((RandomState) (Object) this).router());
        auram$interningInitialized = true;
    }

    @Unique private volatile int auram$horizontalClimateMask = -1;

    @Override
    public int auram$horizontalClimateMask() {
        int mask = auram$horizontalClimateMask;
        if (mask == -1) {
            mask = PreliminaryDensity.horizontalClimateMask(((RandomState) (Object) this).sampler(), MethodHandles.lookup());
            auram$horizontalClimateMask = mask;
        }
        return mask;
    }

    @Unique private volatile StructureClimateColumns.DepthPlan auram$structureClimateDepth;

    @Override
    public StructureClimateColumns.DepthPlan auram$structureClimateDepth() {
        var plan = auram$structureClimateDepth;
        if (plan == null) {
            plan = PreliminaryDensity.columnDepthPlan(((RandomState) (Object) this).sampler().depth(), MethodHandles.lookup());
            auram$structureClimateDepth = plan;
        }
        return plan;
    }

    @Unique private volatile Boolean auram$climateMappingReusable;

    @Override
    public boolean auram$canReuseClimateMapping(MethodHandles.Lookup lookup) {
        Boolean reusable = auram$climateMappingReusable;
        if (reusable == null) {
            reusable = PreliminaryDensity.canShareClimate(((RandomState) (Object) this).router(), lookup);
            auram$climateMappingReusable = reusable;
        }
        return reusable;
    }

    @Unique private volatile Boolean auram$slicesCanBeLimited;

    @Override
    public boolean auram$canLimitSliceRows(MethodHandles.Lookup lookup) {
        Boolean supported = auram$slicesCanBeLimited;
        if (supported == null) {
            supported = PreliminaryDensity.canLimitSliceRows(((RandomState) (Object) this).router(), lookup);
            auram$slicesCanBeLimited = supported;
        }
        return supported;
    }

    @Unique private volatile boolean auram$surfaceCacheInitialized;
    @Unique private PreliminarySurfaceCache auram$surfaceCache;

    @Override
    public PreliminarySurfaceCache auram$preliminarySurfaceCache(NoiseSettings settings, MethodHandles.Lookup lookup) {
        if (!auram$surfaceCacheInitialized) auram$initializeSurfaceCache(settings, lookup);
        var cache = auram$surfaceCache;
        return cache != null && cache.matches(settings) ? cache : null;
    }

    @Unique
    private synchronized void auram$initializeSurfaceCache(NoiseSettings settings, MethodHandles.Lookup lookup) {
        if (auram$surfaceCacheInitialized) return;
        var root = ((RandomState) (Object) this).router().initialDensityWithoutJaggedness();
        if (PreliminaryDensity.canShare(root, lookup)) {
            auram$surfaceCache = new PreliminarySurfaceCache(settings, PreliminaryDensity.monotonicColumnTerms(root, lookup));
        }
        auram$surfaceCacheInitialized = true;
    }
}
