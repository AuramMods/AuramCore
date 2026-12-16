package art.arcane.auram.mixin.controllable;

import com.mrcrayfish.controllable.client.binding.BindingRegistry;
import com.mrcrayfish.controllable.client.binding.ButtonBinding;
import com.mrcrayfish.controllable.client.binding.ButtonBindings;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BindingRegistry.class, remap = false)
abstract class BindingRegistryMixin {
    @Inject(method = "register", at = @At("HEAD"), cancellable = true)
    private void auram$disableRadialMenu(ButtonBinding binding, CallbackInfo callback) {
        if (binding == ButtonBindings.RADIAL_MENU) callback.cancel();
    }
}
