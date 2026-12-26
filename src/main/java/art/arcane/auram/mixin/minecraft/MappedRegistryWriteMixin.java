package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.internal.util.RegistryWrites;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.serialization.Lifecycle;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.spongepowered.asm.mixin.Mixin;

// Forge overrides these writers with its own holder maps. NamespacedDefaultedWrapper inherits them.
@Mixin(value = MappedRegistry.class, targets = "net.minecraftforge.registries.NamespacedWrapper")
abstract class MappedRegistryWriteMixin<T> {
    // The automatic ID is read before registerMapping, so both entry points need the guard.
    @WrapMethod(method = "register")
    private Holder.Reference<T> auram$register(ResourceKey<T> key, T value, Lifecycle lifecycle,
                                               Operation<Holder.Reference<T>> original) {
        return RegistryWrites.run(() -> original.call(key, value, lifecycle));
    }

    @WrapMethod(method = "registerMapping(ILnet/minecraft/resources/ResourceKey;Ljava/lang/Object;Lcom/mojang/serialization/Lifecycle;)Lnet/minecraft/core/Holder$Reference;")
    private Holder.Reference<T> auram$registerMapping(int id, ResourceKey<T> key, T value, Lifecycle lifecycle,
                                                      Operation<Holder.Reference<T>> original) {
        return RegistryWrites.run(() -> original.call(id, key, value, lifecycle));
    }

    @WrapMethod(method = "getOrCreateHolderOrThrow")
    private Holder.Reference<T> auram$createHolder(ResourceKey<T> key, Operation<Holder.Reference<T>> original) {
        return RegistryWrites.run(() -> original.call(key));
    }

    @WrapMethod(method = "createIntrusiveHolder")
    private Holder.Reference<T> auram$createIntrusiveHolder(T value, Operation<Holder.Reference<T>> original) {
        return RegistryWrites.run(() -> original.call(value));
    }

    @WrapMethod(method = "getOrCreateTag")
    private HolderSet.Named<T> auram$createTag(TagKey<T> key, Operation<HolderSet.Named<T>> original) {
        return RegistryWrites.run(() -> original.call(key));
    }
}
