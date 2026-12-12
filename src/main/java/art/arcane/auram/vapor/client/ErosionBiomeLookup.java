package art.arcane.auram.vapor.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/** A cached reference for repeated missing-chunk fallbacks within one synchronous rain capture. */
public final class ErosionBiomeLookup {
    private static final ThreadLocal<ErosionBiomeLookup> ACTIVE = new ThreadLocal<>();
    private Registry<Biome> registry;
    private ResourceKey<Biome> key;
    private Holder.Reference<Biome> value;
    private boolean check;
    private int hits;
    private int misses;

    static ErosionBiomeLookup begin(boolean check) {
        var lookup = new ErosionBiomeLookup();
        lookup.check = check;
        ACTIVE.set(lookup);
        return lookup;
    }

    void finish(String mode, long start) {
        ACTIVE.remove();
        System.out.printf("QA_FALLBACK mode=%s hits=%d misses=%d ns=%d epochMs=%d%n",mode,hits,misses,System.nanoTime()-start,System.currentTimeMillis());
    }

    public static Holder.Reference<Biome> resolve(Registry<Biome> registry, ResourceKey<Biome> key,
                                                   Operation<Holder.Reference<Biome>> original) {
        var cache = ACTIVE.get();
        if (cache == null) return original.call(registry,key);
        if (registry != cache.registry || key != cache.key) {
            cache.value = original.call(registry,key);
            cache.key = key;
            cache.registry = registry;
            cache.misses++;
        } else {
            cache.hits++;
            if (cache.check && original.call(registry,key) != cache.value)
                throw new AssertionError("Unexpected change of biome holder during rain capture");
        }
        return cache.value;
    }
}
