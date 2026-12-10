package art.arcane.auram.client.performance;

import net.minecraft.core.BlockPos;
import org.junit.Test;
import java.util.HashSet;
import java.util.Set;
import static org.junit.Assert.*;

public class AmbientBlockScanTest {
    private static AmbientBlockScan.Bounds box(int x,int y,int z) {
        return new AmbientBlockScan.Bounds(new BlockPos(x,y,z), new BlockPos(x+3,y+4,z+5));
    }
    private static Set<Long> points(AmbientBlockScan.Bounds box) {
        var points = new HashSet<Long>();
        BlockPos.betweenClosed(box.low(),box.high()).forEach(p -> points.add(p.asLong()));
        return points;
    }
    @Test public void movementPlanVisitsEveryChangedBlockOnce() {
        var from=box(-3,12,-5);
        for (int x=-7; x<=2; x++) for (int y=6; y<=16; y++) for (int z=-10; z<=2; z++) {
            var to=box(x,y,z);
            var state=points(from);
            var touched=new HashSet<Long>();
            for (var column : AmbientBlockScan.plan(from,to)) {
                for (int h=column.low(); h<=column.high(); h++) {
                    long pos=BlockPos.asLong(column.x(),h,column.z());
                    assertTrue(touched.add(pos));
                    assertTrue(column.entering() ? state.add(pos) : state.remove(pos));
                }
            }
            assertEquals(points(to),state);
        }
    }
}
