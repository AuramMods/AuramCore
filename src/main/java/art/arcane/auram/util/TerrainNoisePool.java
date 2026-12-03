package art.arcane.auram.util;

import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Idle one-cell terrain samplers, per worker thread. Mapping the noise router dominates a sampler's
 * construction, while moving one only refills its tiny flat caches and clears its aquifer grid.
 * A sampler is never shared between threads and is only pooled while no interpolation is active.
 */
public final class TerrainNoisePool {
    private static final int PER_KEY = 32;
    private static volatile int generation;
    private static final ThreadLocal<Pool> POOLS = ThreadLocal.withInitial(Pool::new);

    private TerrainNoisePool() {}

    /** Drops every thread's samplers lazily, so a stopped world's router can be collected. */
    public static void invalidate() {
        generation++;
    }

    public static NoiseChunk acquire(NoiseBasedChunkGenerator generator, RandomState state, NoiseSettings settings,
                                     int originX, int originZ, Supplier<NoiseChunk> create) {
        Pool pool = POOLS.get();
        if (pool.generation != generation) {
            pool.idle.clear();
            pool.generation = generation;
        }
        ArrayDeque<NoiseChunk> idle = pool.idle.get(new Key(generator, state, settings));
        NoiseChunk noise = idle == null ? null : idle.pollLast();
        if (noise == null) {
            if (TerrainNoiseProbe.ENABLED) TerrainNoiseProbe.CREATED.increment();
            return create.get();
        }
        if (TerrainNoiseProbe.ENABLED) TerrainNoiseProbe.REUSED.increment();
        ((NoiseChunkReuse) noise).auram$reposition(originX, originZ);
        return noise;
    }

    public static void release(NoiseBasedChunkGenerator generator, RandomState state, NoiseSettings settings,
                               NoiseChunk noise) {
        Pool pool = POOLS.get();
        if (pool.generation != generation) return;
        ArrayDeque<NoiseChunk> idle = pool.idle.computeIfAbsent(new Key(generator, state, settings), key -> new ArrayDeque<>());
        if (idle.size() < PER_KEY) idle.addLast(noise);
    }

    private static final class Pool {
        final Map<Key, ArrayDeque<NoiseChunk>> idle = new HashMap<>();
        int generation = TerrainNoisePool.generation;
    }

    /** Generator and state are compared by identity; the clamped settings by value. */
    private record Key(NoiseBasedChunkGenerator generator, RandomState state, NoiseSettings settings) {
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
