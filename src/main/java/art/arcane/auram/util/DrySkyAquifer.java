package art.arcane.auram.util;

import net.minecraft.world.level.ChunkPos;

public interface DrySkyAquifer {
    boolean auram$skipDrySky(int x, int y, int z);

    /** Rebinds the dry-sky bound to another chunk after the owning sampler moves. */
    void auram$resetSky(ChunkPos chunk);
}
