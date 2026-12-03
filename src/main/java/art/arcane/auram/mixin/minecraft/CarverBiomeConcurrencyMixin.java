package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.function.Supplier;

@Mixin(ChunkAccess.class)
public abstract class CarverBiomeConcurrencyMixin {
    @Unique private volatile BiomeGenerationSettings auram$publishedCarverBiome;

    @WrapMethod(method = "carverBiome")
    private BiomeGenerationSettings auram$publishCarverBiome(Supplier<BiomeGenerationSettings> source,
                                                            Operation<BiomeGenerationSettings> original) {
        var biome = auram$publishedCarverBiome;
        if (biome != null) return biome;
        synchronized (this) {
            if (auram$publishedCarverBiome == null) auram$publishedCarverBiome = original.call(source);
            return auram$publishedCarverBiome;
        }
    }
}
