package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.theme.ThemedBook;
import art.arcane.auram.client.adapt.AdaptDarkPalette;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ThemedBook.class, remap = false)
abstract class AdaptThemedBookMixin {
    @ModifyExpressionValue(method = "sheet", at = @At(value = "FIELD",
            target = "Lart/arcane/adapt/client/theme/ThemedBook;PAPER:I"))
    private int auram$tintPaper(int paper, @Local(argsOnly = true, ordinal = 0) int left,
                               @Local(argsOnly = true, ordinal = 2) int right) {
        return AdaptDarkPalette.page(((ThemedBook) (Object) this).owner((left + right) / 2).color('p'));
    }
}
