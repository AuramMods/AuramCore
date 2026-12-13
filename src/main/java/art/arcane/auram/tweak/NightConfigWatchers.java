package art.arcane.auram.tweak;

import com.electronwill.nightconfig.core.file.FileWatcher;
import com.google.common.collect.ForwardingCollection;
import com.google.common.collect.ForwardingConcurrentMap;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Iterator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

public final class NightConfigWatchers {
    private static final Logger LOGGER = LogUtils.getLogger();

    private NightConfigWatchers() {}

    public static void onLoadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(NightConfigWatchers::throttle);
    }

    private static void throttle() {
        int count = 0;
        Throwable firstFailure = null;
        try {
            FileWatcher defaultWatcher = FileWatcher.defaultInstance();
            Field directories = FileWatcher.class.getDeclaredField("watchedDirs");
            directories.setAccessible(true);
            for (Thread thread : Thread.getAllStackTraces().keySet()) {
                if (!thread.getClass().getName().equals(FileWatcher.class.getName() + "$WatcherThread")) continue;
                try {
                    Field enclosing = thread.getClass().getDeclaredField("this$0");
                    enclosing.setAccessible(true);
                    Object watcher = enclosing.get(thread);
                    if (watcher == defaultWatcher) continue; // ModernFix handles this instance.
                    Object map = directories.get(watcher);
                    if (map instanceof ConcurrentHashMap<?, ?> original && map.getClass() == ConcurrentHashMap.class) {
                        directories.set(watcher, new WatchedDirectories<>(original, thread));
                        count++;
                    }
                } catch (ReflectiveOperationException | RuntimeException failure) {
                    if (firstFailure == null) firstFailure = failure;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException failure) {
            firstFailure = failure;
        }
        if (firstFailure != null) LOGGER.warn("Could not throttle all NightConfig watchers", firstFailure);
        LOGGER.info("Throttled {} non-default NightConfig watchers", count);
    }

    private static final class WatchedDirectories<K, V> extends ForwardingConcurrentMap<K, V> {
        private final ConcurrentMap<K, V> original;
        private final Collection<V> values;

        WatchedDirectories(ConcurrentMap<K, V> original, Thread watcher) {
            this.original = original;
            Collection<V> live = original.values();
            this.values = new ForwardingCollection<>() {
                @Override protected Collection<V> delegate() { return live; }

                @Override public Iterator<V> iterator() {
                    if (Thread.currentThread() == watcher) LockSupport.parkNanos(TimeUnit.SECONDS.toNanos(1));
                    return live.iterator();
                }
            };
        }

        @Override protected ConcurrentMap<K, V> delegate() { return original; }
        @Override public Collection<V> values() { return values; }

        // Forward the Java 8 default methods too. In particular, adding a watch uses CHM's atomic computeIfAbsent.
        @Override public V computeIfAbsent(K key, Function<? super K, ? extends V> function) { return original.computeIfAbsent(key, function); }
        @Override public V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends V> function) { return original.computeIfPresent(key, function); }
        @Override public V compute(K key, BiFunction<? super K, ? super V, ? extends V> function) { return original.compute(key, function); }
        @Override public V merge(K key, V value, BiFunction<? super V, ? super V, ? extends V> function) { return original.merge(key, value, function); }
        @Override public V getOrDefault(Object key, V fallback) { return original.getOrDefault(key, fallback); }
        @Override public void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) { original.replaceAll(function); }
        @Override public void forEach(BiConsumer<? super K, ? super V> action) { original.forEach(action); }
    }
}
