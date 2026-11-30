package art.arcane.auram.mixin.tweak;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.bivrik.fancytoasts.client.toast.animation.FancyToastAnimation", remap = false)
abstract class FancyToastTextureMixin {
    @ModifyReturnValue(method = "getColor", at = @At("RETURN"))
    private int auram$darkenToastTexture(int color) {
        // Keep the animator's opacity for the background, banner, and icon backing.
        return (color & 0xFF000000) | ((color & 0xFCFCFC) >>> 2);
    }
}
