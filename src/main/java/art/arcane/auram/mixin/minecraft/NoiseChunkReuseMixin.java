package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BetterCavesSky;
import art.arcane.auram.util.BeardifierSlot;
import art.arcane.auram.util.ChunkNoisePool;
import art.arcane.auram.util.NoiseChunkReuse;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.material.MaterialRuleList;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets a pooled sampler move between origins. Interpolators, cell caches and 2D caches are filled per
 * use or keyed by absolute positions. Flat caches hold origin-relative arrays and are refilled in their
 * creation order, since an outer cache can read an inner one. CacheOnce epochs restart with each
 * interpolation pass, so their remembered epochs are cleared.
 */
@Mixin(NoiseChunk.class)
public abstract class NoiseChunkReuseMixin implements NoiseChunkReuse {
    @Unique private static final int AURAM_SURFACE_CACHE_LIMIT = 4096;
    @Shadow @Final @Mutable private int firstCellX;
    @Shadow @Final @Mutable private int firstCellZ;
    @Shadow @Final @Mutable int firstNoiseX;
    @Shadow @Final @Mutable int firstNoiseZ;
    @Shadow @Final int cellWidth;
    @Shadow @Final int noiseSizeXZ;
    @Shadow @Final private NoiseSettings noiseSettings;
    @Shadow @Final @Mutable private Aquifer aquifer;
    @Shadow @Final @Mutable private NoiseChunk.BlockStateFiller blockStateRule;
    @Shadow @Final private Long2IntMap preliminarySurfaceLevel;
    @Shadow boolean interpolating;
    @Shadow long interpolationCounter;
    @Unique private final ArrayList<NoiseFlatCacheAccess> auram$flatCaches = new ArrayList<>();
    @Unique private final ArrayList<NoiseCacheOnceAccess> auram$cacheOnces = new ArrayList<>();
    @Unique private final ArrayList<NoiseCache2DAccess> auram$cache2Ds = new ArrayList<>();
    @Unique private boolean auram$repositioned;
    @Unique private ChunkNoisePool.Key auram$chunkPool;
    @Unique private BeardifierSlot auram$beardifierSlot;
    @Unique private NoiseRouter auram$mappedRouter;
    @Unique private RandomState auram$random;
    @Unique private NoiseGeneratorSettings auram$generatorSettings;
    @Unique private Aquifer.FluidPicker auram$fluids;

    @Override
    public void auram$bindMappedRouter(NoiseRouter router, RandomState random, NoiseGeneratorSettings settings,
                                      Aquifer.FluidPicker fluids) {
        auram$mappedRouter = router;
        auram$random = random;
        auram$generatorSettings = settings;
        auram$fluids = fluids;
    }

    @Override
    public ChunkNoisePool.Key auram$chunkPool() {
        return auram$chunkPool;
    }

    @Override
    public BeardifierSlot auram$beardifierSlot() {
        return auram$beardifierSlot;
    }

    @Override
    public void auram$bindChunkPool(ChunkNoisePool.Key key, BeardifierSlot slot) {
        auram$chunkPool = key;
        auram$beardifierSlot = slot;
    }

    @Inject(method = "wrapNew", at = @At("RETURN"))
    private void auram$recordOriginCache(DensityFunction function, CallbackInfoReturnable<DensityFunction> cir) {
        // The blend caches are built directly in the constructor, never through wrapNew.
        DensityFunction wrapped = cir.getReturnValue();
        if (wrapped instanceof NoiseFlatCacheAccess flat) auram$flatCaches.add(flat);
        else if (wrapped instanceof NoiseCacheOnceAccess once) auram$cacheOnces.add(once);
        else if (wrapped instanceof NoiseCache2DAccess horizontal) auram$cache2Ds.add(horizontal);
    }

    @Override
    public boolean auram$hasRepositioned() {
        return auram$repositioned;
    }

    @Redirect(method = "initializeForFirstCellX", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;interpolationCounter:J"))
    private void auram$startInterpolationEpoch(NoiseChunk owner, long initialEpoch) {
        interpolationCounter = auram$repositioned ? interpolationCounter + 1 : initialEpoch;
    }

    @Override
    public void auram$reposition(int originX, int originZ) {
        if (interpolating) throw new IllegalStateException("Cannot move a sampler during interpolation");
        auram$repositioned = true;
        firstCellX = Math.floorDiv(originX, cellWidth);
        firstCellZ = Math.floorDiv(originZ, cellWidth);
        firstNoiseX = QuartPos.fromBlock(originX);
        firstNoiseZ = QuartPos.fromBlock(originZ);
        for (NoiseCache2DAccess horizontal : auram$cache2Ds) {
            horizontal.auram$setLastPos2D(ChunkPos.INVALID_CHUNK_POS);
        }
        for (NoiseCacheOnceAccess once : auram$cacheOnces) {
            once.auram$setLastCounter(Long.MIN_VALUE);
            once.auram$setLastArrayCounter(Long.MIN_VALUE);
            once.auram$setLastArray(null);
        }
        for (NoiseFlatCacheAccess flat : auram$flatCaches) {
            double[][] values = flat.auram$values();
            DensityFunction filler = flat.auram$noiseFiller();
            for (int x = 0; x <= noiseSizeXZ; x++) {
                int blockX = QuartPos.toBlock(firstNoiseX + x);
                for (int z = 0; z <= noiseSizeXZ; z++) {
                    values[x][z] = filler.compute(new DensityFunction.SinglePointContext(blockX, 0,
                            QuartPos.toBlock(firstNoiseZ + z)));
                }
            }
        }
        auram$rebuildMaterials(originX, originZ);
        // Heights are keyed by absolute column, so they stay valid. Only bound the table.
        if (preliminarySurfaceLevel.size() > AURAM_SURFACE_CACHE_LIMIT) preliminarySurfaceLevel.clear();
    }

    @Unique
    private void auram$rebuildMaterials(int originX, int originZ) {
        ChunkPos pos = new ChunkPos(SectionPos.blockToSectionCoord(originX), SectionPos.blockToSectionCoord(originZ));
        aquifer = auram$generatorSettings.isAquifersEnabled()
                ? BetterCavesSky.rebuildAquifer(aquifer, () -> Aquifer.create((NoiseChunk) (Object) this, pos,
                        auram$mappedRouter, auram$random.aquiferRandom(), noiseSettings.minY(), noiseSettings.height(), auram$fluids))
                : Aquifer.createDisabled(auram$fluids);
        NoiseChunk.BlockStateFiller aquiferRule = ((MaterialRuleList) blockStateRule).materialRuleList().get(0);
        blockStateRule = new MaterialRuleList(auram$generatorSettings.oreVeinsEnabled()
                ? List.of(aquiferRule, OreVeinifierAccess.auram$create(auram$mappedRouter.veinToggle(),
                        auram$mappedRouter.veinRidged(), auram$mappedRouter.veinGap(), auram$random.oreRandom()))
                : List.of(aquiferRule));
    }
}
