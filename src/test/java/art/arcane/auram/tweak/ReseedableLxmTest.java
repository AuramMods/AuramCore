package art.arcane.auram.tweak;

import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ReseedableLxmTest {
    @Test
    public void reseedingReplaysTheJdkProviderForMixedDraws() {
        var factory = RandomGeneratorFactory.of("L64X128MixRandom");
        var seeds = factory.create(419L);
        var actual = new ReseedableLxm(0);
        for (long seed : new long[]{0, 0, 1, -1, Long.MIN_VALUE, Long.MAX_VALUE, 0x6a09e667f3bcc909L}) {
            checkSequence(actual, factory.create(seed), seed);
        }
        for (int i = 0; i < 256; i++) {
            long seed = seeds.nextLong();
            checkSequence(actual, factory.create(seed), seed);
        }
    }

    private static void checkSequence(ReseedableLxm actual, RandomGenerator expected, long seed) {
        actual.setSeed(seed);
        for (int i = 0; i < 64; i++) {
            assertEquals(expected.nextLong(), actual.nextLong());
            assertEquals(expected.nextInt(), actual.nextInt());
            assertEquals(expected.nextInt(32), actual.nextInt(32));
            assertEquals(expected.nextInt(1_073_741_825), actual.nextInt(1_073_741_825));
            assertEquals(expected.nextBoolean(), actual.nextBoolean());
            assertEquals(Float.floatToRawIntBits(expected.nextFloat()), Float.floatToRawIntBits(actual.nextFloat()));
            assertEquals(Double.doubleToRawLongBits(expected.nextDouble()), Double.doubleToRawLongBits(actual.nextDouble()));
            assertEquals(Double.doubleToRawLongBits(expected.nextGaussian()), Double.doubleToRawLongBits(actual.nextGaussian()));
        }
    }
}
