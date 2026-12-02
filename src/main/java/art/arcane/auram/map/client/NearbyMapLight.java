package art.arcane.auram.map.client;

import net.minecraft.core.BlockPos;

import java.util.function.ToDoubleFunction;
import java.util.random.RandomGenerator;

final class NearbyMapLight {
    private static final int CELLS_PER_AXIS = 4;
    private static final int CELL_WIDTH = 3;
    private static final int RADIUS = 6;
    private static final int MAX_LIGHT = 15;
    private static final float MIN_BRIGHTNESS = 0.40F;

    private NearbyMapLight() {}

    static float sample(BlockPos center, RandomGenerator random, ToDoubleFunction<BlockPos> readLight) {
        var pos = new BlockPos.MutableBlockPos();
        double total = 0;
        int valid = 0;
        // One random position in each of 16 disjoint cells, distributed around the
        // player's eye position. The sample pattern is independent of the camera.
        for (int z = 0; z < CELLS_PER_AXIS; z++) {
            for (int x = 0; x < CELLS_PER_AXIS; x++) {
                pos.set(center.getX() + offset(x, random), center.getY() + random.nextInt(-1, 2),
                        center.getZ() + offset(z, random));
                double light = readLight.applyAsDouble(pos);
                if (light >= 0) {
                    total += light;
                    valid++;
                }
            }
        }
        if (valid == 0) {
            double centerLight = readLight.applyAsDouble(center);
            return centerLight < 0 ? Float.NaN : brightness(centerLight);
        }
        return brightness(total / valid);
    }

    private static int offset(int cell, RandomGenerator random) {
        return cell * CELL_WIDTH - RADIUS + random.nextInt(CELL_WIDTH) + (cell >= 2 ? 1 : 0);
    }

    static double skyLightReduction(float sunlight) {
        // Convert the fullscreen map's brightness to a loss on the local light scale.
        return MAX_LIGHT * (1.0 - sunlight) / (1.0 - MIN_BRIGHTNESS);
    }

    static double effectiveLight(int blockLight, int skyLight, double skyReduction) {
        return Math.max(blockLight, skyLight - skyReduction);
    }

    private static float brightness(double light) {
        // Leave enough contrast to navigate even with no usable light.
        return (float) (MIN_BRIGHTNESS + (1.0 - MIN_BRIGHTNESS) * light / MAX_LIGHT);
    }
}
