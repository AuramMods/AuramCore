package art.arcane.auram.internal.util;

import com.mojang.serialization.Lifecycle;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.Test;

import java.util.ArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class RegistryWritesTest {
    @Test(timeout = 30000)
    public void parallelRegistrationsPreserveEveryKeyHolderAndId() throws Exception {
        var workers = Executors.newFixedThreadPool(4);
        try {
            for (int round = 0; round < 100; round++) {
                var registry = emptyRegistry();
                var values = new Object[256];
                var start = new CyclicBarrier(4);
                var futures = new ArrayList<Future<?>>();
                for (int worker = 0; worker < 4; worker++) {
                    int offset = worker;
                    futures.add(workers.submit(() -> {
                        start.await();
                        for (int i = offset; i < values.length; i += 4) {
                            var key = ResourceLocation.parse("auram:test_" + i);
                            var value = new Object();
                            values[i] = value;
                            RegistryWrites.run(() -> Registry.register(registry, key, value));
                        }
                        return null;
                    }));
                }
                for (var future : futures) future.get();
                assertEquals(values.length, registry.size());
                for (int i = 0; i < values.length; i++) {
                    var value = values[i];
                    var key = ResourceKey.create(registry.key(), ResourceLocation.parse("auram:test_" + i));
                    assertSame(value, registry.get(key));
                    assertSame(value, registry.get(key.location()));
                    assertSame(value, registry.getHolder(key).orElseThrow().value());
                    assertSame(value, registry.byId(registry.getId(value)));
                }
            }
        } finally {
            workers.shutdownNow();
        }
    }

    @Test(timeout = 10000)
    public void nestedWritesCanRegisterInEitherRegistry() throws Exception {
        var first = emptyRegistry();
        var second = emptyRegistry();
        var key = ResourceLocation.parse("auram:nested");
        var value = new Object();
        RegistryWrites.run(() -> {
            RegistryWrites.run(() -> Registry.register(first, key, value));
            return RegistryWrites.run(() -> Registry.register(second, key, value));
        });
        assertSame(value, first.byId(0));
        assertSame(value, second.byId(0));
    }

    // Plain JUnit has no Mixin transformer. Construct just one real registry without booting the game
    // or initializing BuiltInRegistries, then apply the production write guard at the call site.
    @SuppressWarnings("unchecked")
    private static MappedRegistry<Object> emptyRegistry() throws ReflectiveOperationException {
        var constructor = ResourceKey.class.getDeclaredConstructor(ResourceLocation.class, ResourceLocation.class);
        constructor.setAccessible(true);
        ResourceKey<Registry<Object>> key = constructor.newInstance(
                ResourceLocation.parse("minecraft:root"), ResourceLocation.parse("auram:test"));
        var bootstrapped = Bootstrap.class.getDeclaredField("isBootstrapped");
        bootstrapped.setAccessible(true);
        boolean previous = bootstrapped.getBoolean(null);
        try {
            bootstrapped.setBoolean(null, true);
            return new MappedRegistry<>(key, Lifecycle.stable());
        } finally {
            bootstrapped.setBoolean(null, previous);
        }
    }
}
