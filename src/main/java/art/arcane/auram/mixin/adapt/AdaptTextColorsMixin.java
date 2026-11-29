package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.MinecraftUiDraw;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MinecraftUiDraw.class, remap = false)
abstract class AdaptTextColorsMixin {
    @ModifyVariable(method = "text", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int auram$readableText(int color) {
        return AdaptDarkPalette.text(color);
    }

    @ModifyVariable(method = "wrappedText", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private int auram$readableWrappedText(int color) {
        return AdaptDarkPalette.text(color);
    }
}
