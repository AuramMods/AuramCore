package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;

/** A mapped NoiseChunk that can move to another origin without remapping its router. */
public interface NoiseChunkReuse {
    void auram$bindMappedRouter(NoiseRouter router, RandomState random, NoiseGeneratorSettings settings,
                               Aquifer.FluidPicker fluids);

    /** Moves an idle sampler to a new block origin. Every origin-dependent cache is refilled or cleared. */
    void auram$reposition(int originX, int originZ);

    boolean auram$hasRepositioned();

    /** The pool this chunk sampler returns to, or null for samplers built the vanilla way. */
    ChunkNoisePool.Key auram$chunkPool();

    BeardifierSlot auram$beardifierSlot();

    void auram$bindChunkPool(ChunkNoisePool.Key key, BeardifierSlot slot);
}
