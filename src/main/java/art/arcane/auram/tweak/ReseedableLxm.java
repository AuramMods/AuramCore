package art.arcane.auram.tweak;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.world.level.levelgen.RandomSupport;

import java.util.random.RandomGenerator;

/** Long-seeded L64X128MixRandom. RandomGenerator derives all other draws from nextLong. */
final class ReseedableLxm implements RandomGenerator {
    private long increment;
    private long lcg;
    private long x0;
    private long x1;

    ReseedableLxm(long seed) {
        setSeed(seed);
    }

    void setSeed(long seed) {
        long input = seed ^ RandomSupport.SILVER_RATIO_64;
        increment = HashCommon.murmurHash3(input) | 1L;
        lcg = 1L;
        x0 = RandomSupport.mixStafford13(input);
        x1 = RandomSupport.mixStafford13(input + RandomSupport.GOLDEN_RATIO_64);
    }

    @Override
    public long nextLong() {
        long result = lcg + x0;
        lcg = 0xd1342543de82ef95L * lcg + increment;
        long xor = x1 ^ x0;
        x0 = Long.rotateLeft(x0, 24) ^ xor ^ (xor << 16);
        x1 = Long.rotateLeft(xor, 37);

        result = (result ^ (result >>> 32)) * 0xdaba0b6eb09322e3L;
        result = (result ^ (result >>> 32)) * 0xdaba0b6eb09322e3L;
        return result ^ (result >>> 32);
    }
}
