package art.arcane.auram.map.client;

import net.minecraft.core.BlockPos;

import java.util.function.ToIntFunction;
import java.util.random.RandomGenerator;

final class NearbyMapLight {
    private static final int CELLS_PER_AXIS = 4;
    private static final int CELL_WIDTH = 3;
    private static final int RADIUS = 6;

    private NearbyMapLight() {}

    static float sample(BlockPos center, RandomGenerator random, ToIntFunction<BlockPos> readLight) {
        var pos = new BlockPos.MutableBlockPos();
        int total = 0;
        int valid = 0;
        // One random position in each of 16 disjoint cells, distributed around the
        // player's eye position. The sample pattern is independent of the camera.
        for (int z = 0; z < CELLS_PER_AXIS; z++) {
            for (int x = 0; x < CELLS_PER_AXIS; x++) {
                pos.set(center.getX() + offset(x, random), center.getY() + random.nextInt(-1, 2),
                        center.getZ() + offset(z, random));
                int light = readLight.applyAsInt(pos);
                if (light >= 0) {
                    total += light;
                    valid++;
                }
            }
        }
        if (valid == 0) {
            int centerLight = readLight.applyAsInt(center);
            return centerLight < 0 ? Float.NaN : brightness(centerLight);
        }
        return brightness((float) total / valid);
    }

    private static int offset(int cell, RandomGenerator random) {
        return cell * CELL_WIDTH - RADIUS + random.nextInt(CELL_WIDTH) + (cell >= 2 ? 1 : 0);
    }

    private static float brightness(float light) {
        // Leave enough contrast to navigate even with no usable light.
        return 0.40F + 0.60F * (light / 15);
    }
}
