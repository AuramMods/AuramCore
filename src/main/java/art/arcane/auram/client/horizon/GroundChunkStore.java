package art.arcane.auram.client.horizon;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.function.LongFunction;

/** Living Horizon's render and terrain callback threads share the same chunk objects. */
public final class GroundChunkStore<V> {
    private final Long2ObjectOpenHashMap<V> chunks = new Long2ObjectOpenHashMap<>();

    public synchronized V get(long key) {
        return chunks.get(key);
    }

    public synchronized V computeIfAbsent(long key, LongFunction<V> constructor) {
        V chunk = chunks.get(key);
        if (chunk == null) {
            chunk = constructor.apply(key);
            chunks.put(key, chunk);
        }
        return chunk;
    }

    public synchronized V remove(long key) {
        return chunks.remove(key);
    }

    public synchronized int size() {
        return chunks.size();
    }

    public synchronized void clear() {
        chunks.clear();
    }

    public synchronized Collection<V> values() {
        return new ArrayList<>(chunks.values());
    }

    public synchronized long[] keys() {
        return chunks.keySet().toLongArray();
    }
}
