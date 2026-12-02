package art.arcane.auram.compat.iceandfire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import org.junit.Test;

import static org.junit.Assert.*;

public class HiveEntranceBoundsTest {
    @Test
    public void reportedNorthboundTunnelReachesSurfaceInsideWritableChunks() {
        ChunkPos center = new ChunkPos(8, 100);
        BlockPos start = new BlockPos(center.getMiddleBlockX(), 65, center.getMinBlockZ());
        // In the original loop the tunnel's decoration reaches chunk 8,91.
        assertEquals(new ChunkPos(8, 91), new ChunkPos(start.north(129)));
        checkClimb(center, start, Direction.NORTH, 220);
    }

    @Test
    public void worksAcrossZeroAndForEveryHeading() {
        ChunkPos center = new ChunkPos(-1, 0);
        for (var heading : Direction.Plane.HORIZONTAL) {
            checkClimb(center, new BlockPos(-8, 0, 8), heading, 1024);
        }
    }

    private static void checkClimb(ChunkPos center, BlockPos start, Direction initial, int rise) {
        var bounds = HiveEntranceBounds.forRegion(center, 1, 4);
        BlockPos cursor = start;
        Direction heading = initial;
        boolean turned = false;
        for (int i = 0; i < rise; ++i) {
            assertTrue(bounds.contains(cursor.getX(), cursor.getZ()));
            var next = bounds.nextDirection(cursor, heading);
            if (i == 0) assertEquals(initial, next);
            turned |= next != heading;
            cursor = cursor.above().relative(next);
            for (int dx : new int[]{-9, 9}) {
                for (int dz : new int[]{-9, 9}) {
                    ChunkPos edge = new ChunkPos(cursor.offset(dx, 0, dz));
                    assertTrue(center.getChessboardDistance(edge) <= 1);
                }
            }
            heading = next;
        }
        assertTrue(turned);
        assertEquals(start.getY() + rise, cursor.getY());
    }

    @Test
    public void reservesFullCapBeforeRegisteringAnEntrance() {
        var bounds = HiveEntranceBounds.forRegion(new ChunkPos(0, 0), 1, 4);
        assertTrue(bounds.contains(-7, 22));
        assertFalse(bounds.contains(-8, 0));
        assertFalse(bounds.contains(0, 23));
    }
}
