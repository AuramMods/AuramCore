package art.arcane.auram.mixin.minecraft;

import net.minecraft.util.CubicSampler;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(CubicSampler.class)
abstract class CubicSamplerMixin {
    @Shadow @Final private static double[] GAUSSIAN_SAMPLE_KERNEL;

    /**
     * @author Auram
     * @reason Accumulate the original weighted samples without building intermediate vectors.
     */
    @Overwrite
    public static Vec3 gaussianSampleVec3(Vec3 position, CubicSampler.Vec3Fetcher fetcher) {
        int x = Mth.floor(position.x());
        int y = Mth.floor(position.y());
        int z = Mth.floor(position.z());
        double dx = position.x() - x;
        double dy = position.y() - y;
        double dz = position.z() - z;
        double sumX = 0.0;
        double sumY = 0.0;
        double sumZ = 0.0;
        double total = 0.0;

        for (int i = 0; i < 6; i++) {
            double wx = Mth.lerp(dx, GAUSSIAN_SAMPLE_KERNEL[i + 1], GAUSSIAN_SAMPLE_KERNEL[i]);
            for (int j = 0; j < 6; j++) {
                double wy = Mth.lerp(dy, GAUSSIAN_SAMPLE_KERNEL[j + 1], GAUSSIAN_SAMPLE_KERNEL[j]);
                for (int k = 0; k < 6; k++) {
                    double wz = Mth.lerp(dz, GAUSSIAN_SAMPLE_KERNEL[k + 1], GAUSSIAN_SAMPLE_KERNEL[k]);
                    double weight = wx * wy * wz;
                    total += weight;
                    Vec3 sample = fetcher.fetch(x - 2 + i, y - 2 + j, z - 2 + k);
                    if (sample.getClass() == Vec3.class) {
                        sumX += sample.x * weight;
                        sumY += sample.y * weight;
                        sumZ += sample.z * weight;
                    } else {
                        // A modded fetcher may return a vector with its own scale or multiply method.
                        Vec3 scaled = sample.scale(weight);
                        sumX += scaled.x;
                        sumY += scaled.y;
                        sumZ += scaled.z;
                    }
                }
            }
        }
        double reciprocal = 1.0 / total;
        return new Vec3(sumX * reciprocal, sumY * reciprocal, sumZ * reciprocal);
    }
}
