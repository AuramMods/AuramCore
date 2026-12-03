package art.arcane.auram.util;

/** A mapped NoiseChunk that can move to another origin without remapping its router. */
public interface NoiseChunkReuse {
    /** Moves an idle sampler to a new block origin. Every origin-dependent cache is refilled or cleared. */
    void auram$reposition(int originX, int originZ);
}
