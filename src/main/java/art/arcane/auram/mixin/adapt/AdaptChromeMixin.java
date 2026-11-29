package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.UiChrome;
import art.arcane.adapt.client.ui.kit.UiRect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = UiChrome.class, remap = false)
abstract class AdaptChromeMixin {
    @Inject(method = "paint", at = @At("HEAD"), cancellable = true)
    private static void auram$drawDarkSurfaces(UiDraw draw, String name, String state, UiRect box,
                                               CallbackInfoReturnable<Boolean> cir) {
        // These textures contain baked parchment. The kit's fallback uses the same dark
        // colors as the book, with the original bounds, layouts and interaction states.
        switch (name) {
            case "panel", "button", "button_primary", "button_destructive", "tile", "tooltip", "field", "chip", "spine" ->
                    cir.setReturnValue(false);
        }
    }
}
