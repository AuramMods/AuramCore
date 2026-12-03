package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Idle chunk samplers. A chunk takes one when its biomes are filled and returns it after carvers,
 * so biomes, noise, surface and carvers run on the same sampler as vanilla, while each chunk in
 * flight still owns its sampler exclusively. Stage handoffs are ordered by the chunk futures.
 */
public final class ChunkNoisePool {
    private static final int PER_KEY = 128;
    private static final Map<Key, Idle> IDLE = new ConcurrentHashMap<>();

    private ChunkNoisePool() {}

    public static void invalidate() {
        IDLE.clear();
    }

    public static Key key(NoiseBasedChunkGenerator generator, RandomState state, NoiseSettings settings) {
        return new Key(generator, state, settings);
    }

    public static NoiseChunk acquire(Key key) {
        Idle idle = IDLE.get(key);
        if (idle == null) return null;
        NoiseChunk noise = idle.samplers.pollLast();
        if (noise != null) idle.size.decrementAndGet();
        return noise;
    }

    public static void release(Key key, NoiseChunk noise) {
        Idle idle = IDLE.computeIfAbsent(key, ignored -> new Idle());
        if (idle.size.incrementAndGet() > PER_KEY) {
            idle.size.decrementAndGet();
            return;
        }
        idle.samplers.addLast(noise);
    }

    private static final class Idle {
        final ConcurrentLinkedDeque<NoiseChunk> samplers = new ConcurrentLinkedDeque<>();
        final AtomicInteger size = new AtomicInteger();
    }

    /** Generator and state are compared by identity; the clamped settings by value. */
    public record Key(NoiseBasedChunkGenerator generator, RandomState state, NoiseSettings settings) {
        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.generator == generator && key.state == state
                    && key.settings.equals(settings);
        }

        @Override
        public int hashCode() {
            return (System.identityHashCode(generator) * 31 + System.identityHashCode(state)) * 31 + settings.hashCode();
        }
    }
}
