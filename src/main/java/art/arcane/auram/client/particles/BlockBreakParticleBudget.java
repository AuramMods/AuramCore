package art.arcane.auram.client.particles;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.random.RandomGenerator;

public final class BlockBreakParticleBudget {
    private BlockBreakParticleBudget() {
    }

    /** Returns false when the original Fancy Block Particles traversal fits in the budget. */
    public static boolean emitCapped(VoxelShape shape, int particlesPerAxis, RandomGenerator random,
                                     PositionConsumer emit) {
        if (shape == Shapes.block() || shape.isEmpty()) {
            return false;
        }

        long cubeAxis = axisCount(1.0, particlesPerAxis);
        long cubeCount = cubeAxis * cubeAxis * cubeAxis;
        long limit = cubeCount + cubeCount / 2;
        Sampling sampling = new Sampling(particlesPerAxis, random, emit, limit);
        shape.forAllBoxes(sampling::countBox);
        if (sampling.candidateCount <= limit) {
            return false;
        }

        sampling.chooseNextCandidate();
        shape.forAllBoxes(sampling::emitBox);
        return true;
    }

    private static int axisCount(double extent, int particlesPerAxis) {
        // Match Fancy Block Particles' per-box grid, including its minimum of two samples per axis.
        return Math.max(2, Mth.ceil(extent * particlesPerAxis));
    }

    @FunctionalInterface
    public interface PositionConsumer {
        void accept(double x, double y, double z);
    }

    private static final class Sampling {
        private final int particlesPerAxis;
        private final RandomGenerator random;
        private final PositionConsumer emit;
        private final long limit;
        private long candidateCount;
        private long boxStart;
        private long sampleIndex;
        private long nextCandidate;

        private Sampling(int particlesPerAxis, RandomGenerator random, PositionConsumer emit, long limit) {
            this.particlesPerAxis = particlesPerAxis;
            this.random = random;
            this.emit = emit;
            this.limit = limit;
        }

        private void countBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            candidateCount += (long) axisCount(Math.min(1.0, maxX - minX), particlesPerAxis)
                    * axisCount(Math.min(1.0, maxY - minY), particlesPerAxis)
                    * axisCount(Math.min(1.0, maxZ - minZ), particlesPerAxis);
        }

        private void emitBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            double dx = Math.min(1.0, maxX - minX);
            double dy = Math.min(1.0, maxY - minY);
            double dz = Math.min(1.0, maxZ - minZ);
            int nx = axisCount(dx, particlesPerAxis);
            int ny = axisCount(dy, particlesPerAxis);
            int nz = axisCount(dz, particlesPerAxis);
            long slice = (long) ny * nz;
            long boxEnd = boxStart + nx * slice;
            while (nextCandidate < boxEnd) {
                long index = nextCandidate - boxStart;
                double x = minX + (index / slice + 0.5) / nx * dx;
                double y = minY + (index / nz % ny + 0.5) / ny * dy;
                double z = minZ + (index % nz + 0.5) / nz * dz;
                emit.accept(x, y, z);
                chooseNextCandidate();
            }
            boxStart = boxEnd;
        }

        private void chooseNextCandidate() {
            // One original grid point per interval across the whole shape. Randomizing within each
            // interval avoids repeatedly selecting the same corner when neighboring boxes are alike.
            long start = sampleIndex * candidateCount / limit;
            sampleIndex++;
            long end = sampleIndex * candidateCount / limit;
            nextCandidate = start == candidateCount ? candidateCount : start + random.nextLong(end - start);
        }
    }
}
