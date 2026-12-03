package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.BetterCavesSky;
import art.arcane.auram.util.BeardifierSlot;
import art.arcane.auram.util.ChunkNoisePool;
import art.arcane.auram.util.EmptyBeardifier;
import art.arcane.auram.util.NoiseChunkReuse;
import art.arcane.auram.util.TerrainNoiseProbe;
import art.arcane.auram.util.WorldgenToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Chunk samplers are pooled only for the vanilla generator class with an empty blender. A sampler
 * is taken when a chunk first needs one (biome fill) and returned after carvers, after which vanilla
 * never reads it. Aether and Aether Redux read a chunk's sampler while placing features, so their
 * noise settings keep the vanilla lifetime.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class ChunkNoiseReuseMixin {
    @Unique private int auram$poolable;

    @WrapOperation(method = "createNoiseChunk", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseChunk;forChunk(Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/world/level/levelgen/RandomState;Lnet/minecraft/world/level/levelgen/DensityFunctions$BeardifierOrMarker;Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;Lnet/minecraft/world/level/levelgen/Aquifer$FluidPicker;Lnet/minecraft/world/level/levelgen/blending/Blender;)Lnet/minecraft/world/level/levelgen/NoiseChunk;"))
    private NoiseChunk auram$pooledChunkNoise(ChunkAccess chunk, RandomState random,
            DensityFunctions.BeardifierOrMarker beardifier, NoiseGeneratorSettings settings,
            Aquifer.FluidPicker fluids, Blender blender, Operation<NoiseChunk> original) {
        if (!WorldgenToggles.reuseChunkNoise || blender != Blender.empty() || !auram$poolable()
                || !BetterCavesSky.canRebuildAquifer()) {
            return original.call(chunk, random, beardifier, settings, fluids, blender);
        }
        NoiseBasedChunkGenerator self = (NoiseBasedChunkGenerator) (Object) this;
        var key = ChunkNoisePool.key(self, random, settings.noiseSettings().clampToHeightAccessor(chunk));
        var simplified = EmptyBeardifier.simplify(beardifier);
        NoiseChunk noise = ChunkNoisePool.acquire(key);
        if (noise != null) {
            if (TerrainNoiseProbe.ENABLED) TerrainNoiseProbe.CHUNK_REUSED.increment();
            var reuse = (NoiseChunkReuse) noise;
            reuse.auram$beardifierSlot().set(simplified);
            reuse.auram$reposition(chunk.getPos().getMinBlockX(), chunk.getPos().getMinBlockZ());
            return noise;
        }
        if (TerrainNoiseProbe.ENABLED) TerrainNoiseProbe.CHUNK_CREATED.increment();
        var slot = new BeardifierSlot(simplified);
        noise = original.call(chunk, random, slot, settings, fluids, blender);
        ((NoiseChunkReuse) noise).auram$bindChunkPool(key, slot);
        return noise;
    }

    @Inject(method = "applyCarvers", at = @At("RETURN"))
    private void auram$releaseChunkNoise(WorldGenRegion region, long seed, RandomState random, BiomeManager biomes,
                                         StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step,
                                         CallbackInfo ci) {
        var access = (ChunkNoiseAccess) chunk;
        NoiseChunk noise = access.auram$noiseChunk();
        if (noise == null) return;
        var reuse = (NoiseChunkReuse) noise;
        if (reuse.auram$chunkPool() == null) return;
        access.auram$setNoiseChunk(null);
        // Drop the structure pieces now rather than when the sampler is next taken.
        reuse.auram$beardifierSlot().set(EmptyBeardifier.empty());
        ChunkNoisePool.release(reuse.auram$chunkPool(), noise);
    }

    @Unique
    private boolean auram$poolable() {
        if (auram$poolable == 0) {
            NoiseBasedChunkGenerator self = (NoiseBasedChunkGenerator) (Object) this;
            boolean vanilla = self.getClass() == NoiseBasedChunkGenerator.class;
            boolean aether = self.generatorSettings().unwrapKey()
                    .map(key -> key.location().getNamespace().equals("aether")).orElse(false);
            auram$poolable = vanilla && !aether ? 1 : -1;
        }
        return auram$poolable > 0;
    }
}
