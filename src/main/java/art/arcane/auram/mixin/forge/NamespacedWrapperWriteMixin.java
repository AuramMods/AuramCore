package art.arcane.auram.mixin.forge;

import art.arcane.auram.internal.util.RegistryWrites;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraftforge.registries.RegistryManager;
import org.spongepowered.asm.mixin.Mixin;

import java.util.Set;
import java.util.function.Supplier;

@Mixin(targets = "net.minecraftforge.registries.NamespacedWrapper", remap = false)
abstract class NamespacedWrapperWriteMixin<T> {
    // Direct Forge registrations also reach these maps through the add callback.
    @WrapMethod(method = "onAdded", remap = false)
    private Holder.Reference<T> auram$onAdded(RegistryManager stage, int id, ResourceKey<T> key, T value, T oldValue,
                                              Operation<Holder.Reference<T>> original) {
        return RegistryWrites.run(() -> original.call(stage, id, key, value, oldValue));
    }

    @WrapMethod(method = "addOptionalTag", remap = false)
    private void auram$addOptionalTag(TagKey<T> key, Set<? extends Supplier<T>> defaults, Operation<Void> original) {
        RegistryWrites.run(() -> original.call(key, defaults));
    }
}
