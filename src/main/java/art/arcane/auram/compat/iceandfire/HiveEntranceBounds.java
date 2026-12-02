package art.arcane.auram.compat.iceandfire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;

/** Horizontal space left for the entrance after reserving its surface chamber at every step. */
public record HiveEntranceBounds(int minX, int maxX, int minZ, int maxZ) {
    public static HiveEntranceBounds forRegion(ChunkPos center, int writeRadius, int tunnelSize) {
        // generateSphereRespectAir adds four to the tunnel size, then up to one random block.
        int margin = tunnelSize + 5;
        int reach = writeRadius * 16;
        return new HiveEntranceBounds(center.getMinBlockX() - reach + margin, center.getMaxBlockX() + reach - margin,
                center.getMinBlockZ() - reach + margin, center.getMaxBlockZ() + reach - margin);
    }

    public boolean contains(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    public Direction nextDirection(BlockPos cursor, Direction heading) {
        return contains(cursor.getX() + heading.getStepX(), cursor.getZ() + heading.getStepZ())
                ? heading : heading.getOpposite();
    }
}
