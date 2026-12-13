package art.arcane.auram.util;

import net.minecraft.world.level.ChunkPos;

import java.util.concurrent.atomic.AtomicLong;

public interface ChunkActivityWindow {
    byte UNKNOWN = 0;
    byte INACTIVE = 1;
    byte ACTIVE = 2;

    // An entry can belong to multiple maps. A write invalidates all earlier window results.
    AtomicLong REVISION = new AtomicLong();

    boolean auram$tracksChunkWrites();

    byte auram$scanWindow(ChunkPos center);

    interface Owner {
        byte auram$activityNear(ChunkActivityWindow map, ChunkPos center, int tick);
    }
}
