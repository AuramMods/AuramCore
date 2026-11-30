package art.arcane.auram.client.particles;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.SplittableRandom;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BlockBreakParticleBudgetTest {
    @Test
    public void keepsOriginalDebrisForAFullCubeAndModeratelyComplexShapes() {
        var particles = new ArrayList<Vec3>();
        var random = new SplittableRandom(20);
        assertFalse(BlockBreakParticleBudget.emitCapped(Shapes.block(), 3, random,
                (x, y, z) -> particles.add(new Vec3(x, y, z))));
        // Four separate small boxes generate 32 particles, more than stone and below the limit of 40.
        assertFalse(BlockBreakParticleBudget.emitCapped(separatedBoxes(4), 3, random,
                (x, y, z) -> particles.add(new Vec3(x, y, z))));
        assertTrue(particles.isEmpty());
    }

    @Test
    public void capsDebrisAndKeepsSamplesInTheShapeAcrossItsWidth() {
        VoxelShape shape = separatedBoxes(8);
        var boxes = shape.toAabbs();
        var particles = new ArrayList<Vec3>();
        assertTrue(BlockBreakParticleBudget.emitCapped(shape, 3, new SplittableRandom(21),
                (x, y, z) -> particles.add(new Vec3(x, y, z))));
        assertEquals(40, particles.size());
        assertEquals(40, new HashSet<>(particles).size());
        assertTrue(particles.stream().allMatch(particle -> boxes.stream().anyMatch(box -> box.contains(particle))));
        assertTrue(boxes.stream().allMatch(box -> particles.stream().anyMatch(box::contains)));
    }

    @Test
    public void derivesTheCapFromTheConfiguredDensityIncludingTheMinimumGrid() {
        VoxelShape shape = separatedBoxes(16);
        for (int particlesPerAxis : new int[] {0, 4}) {
            var particles = new ArrayList<Vec3>();
            assertTrue(BlockBreakParticleBudget.emitCapped(shape, particlesPerAxis, new SplittableRandom(21),
                    (x, y, z) -> particles.add(new Vec3(x, y, z))));
            assertEquals(particlesPerAxis == 0 ? 12 : 96, particles.size());
        }
    }

    private static VoxelShape separatedBoxes(int count) {
        VoxelShape shape = Shapes.empty();
        for (int index = 0; index < count; index++) {
            double minX = (double) index / count;
            double maxX = (index + 0.5) / count;
            shape = Shapes.or(shape, Shapes.box(minX, 0.25, 0.25, maxX, 0.5, 0.5));
        }
        return shape;
    }
}
