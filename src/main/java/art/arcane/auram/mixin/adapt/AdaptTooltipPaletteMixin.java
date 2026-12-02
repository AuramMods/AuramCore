package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.KitScreen;
import art.arcane.adapt.client.ui.kit.Tooltip;
import art.arcane.adapt.client.ui.kit.UiTheme;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = KitScreen.class, remap = false)
abstract class AdaptTooltipPaletteMixin {
    @WrapOperation(method = "renderTooltip", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/kit/Tooltip;render(Lart/arcane/adapt/client/ui/UiDraw;Lart/arcane/adapt/client/ui/kit/UiTheme;IIIIF)V"))
    private void auram$useReadableTooltipColors(Tooltip tooltip, UiDraw draw, UiTheme theme,
                                                int x, int y, int screenWidth, int screenHeight, float progress,
                                                Operation<Void> original) {
        // Inline legacy colors, such as the gray Knowledge and Power descriptions, override the theme's text color.
        draw.legacyPalette(AdaptDarkPalette.LEGACY_TEXT);
        try {
            original.call(tooltip, draw, theme, x, y, screenWidth, screenHeight, progress);
        } finally {
            draw.legacyPalette(theme.legacyColours());
        }
    }
}
