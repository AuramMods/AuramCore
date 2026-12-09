package art.arcane.auram.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;

/** Mark template block entities in the generation cache before a live chunk exists. */
public final class WorldgenBlockEntityChanges {
    private record Change(WorldGenRegion region, BlockPos position) {}

    private static final ThreadLocal<Change> ACTIVE = new ThreadLocal<>();

    private WorldgenBlockEntityChanges() {}

    public static void mark(WorldGenRegion region, BlockPos position, Runnable setChanged) {
        Change previous = ACTIVE.get();
        ACTIVE.set(new Change(region, position));
        try {
            setChanged.run();
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static boolean markGenerationChunk(ServerLevel level, BlockPos position) {
        Change change = ACTIVE.get();
        if (change == null || change.region.getLevel() != level || !change.position.equals(position)) {
            return false;
        }
        // A live comparator update can wait for this chunk or its neighbor to reach FULL.
        change.region.getChunk(position.getX() >> 4, position.getZ() >> 4).setUnsaved(true);
        return true;
    }
}
