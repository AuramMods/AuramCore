package art.arcane.auram.util;

/** A mapped NoiseChunk that can move to another origin without remapping its router. */
public interface NoiseChunkReuse {
    /** Moves an idle sampler to a new block origin. Every origin-dependent cache is refilled or cleared. */
    void auram$reposition(int originX, int originZ);

    /** The pool this chunk sampler returns to, or null for samplers built the vanilla way. */
    ChunkNoisePool.Key auram$chunkPool();

    BeardifierSlot auram$beardifierSlot();

    void auram$bindChunkPool(ChunkNoisePool.Key key, BeardifierSlot slot);
}
