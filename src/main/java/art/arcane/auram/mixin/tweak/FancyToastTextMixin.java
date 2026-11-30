package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.ToastAppearance;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.bivrik.fancytoasts.platform.utility.FancyToastType", remap = false)
abstract class FancyToastTextMixin {
    @ModifyReturnValue(method = "getMainColor", at = @At("RETURN"))
    private int auram$brightenToastTitle(int color) {
        // Lighten each RGB channel toward white while keeping the advancement type's hue.
        return (color & 0xFF000000) | 0x808080 | ((color & 0xFEFEFE) >>> 1);
    }

    @ModifyReturnValue(method = "getSecondaryColor", at = @At("RETURN"))
    private int auram$brightenToastDetail(int color) {
        return ToastAppearance.DETAIL_TEXT;
    }
}
