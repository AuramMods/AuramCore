package art.arcane.auram.mixin.vapor;

import art.arcane.auram.vapor.client.ErosionBiomeLookup;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
abstract class ClientFallbackBiomeMixin {
    @WrapOperation(method = "getUncachedNoiseBiome", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/Registry;getHolderOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/Holder$Reference;"))
    private Holder.Reference<Biome> auram$readFallback(Registry<Biome> registry, ResourceKey<Biome> key,
                                                        Operation<Holder.Reference<Biome>> original) {
        return ErosionBiomeLookup.resolve(registry,key,original);
    }
}
