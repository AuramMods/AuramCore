package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.TextBox;
import art.arcane.auram.client.adapt.AdaptBookText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TextBox.class, remap = false)
abstract class AdaptBookDescriptionMixin {
    @WrapOperation(method = "textHeight", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedHeight(Ljava/lang/String;I)I"))
    private int auram$measureDescription(UiDraw draw, String text, int width, Operation<Integer> height) {
        if (!auram$isBookDescription()) return height.call(draw, text, width);
        return AdaptBookText.scaledHeight(height.call(draw, text, AdaptBookText.wrapWidth(width)));
    }

    @WrapOperation(method = "paintText", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedText(Ljava/lang/String;IIIIZ)I"))
    private int auram$drawDescription(UiDraw draw, String text, int x, int y, int width, int color, boolean shadow,
                                     Operation<Integer> wrappedText) {
        return auram$isBookDescription() ? AdaptBookText.draw(draw, text, x, y, width, color, shadow)
                : wrappedText.call(draw, text, x, y, width, color, shadow);
    }

    @Unique
    private boolean auram$isBookDescription() {
        String id = ((TextBox) (Object) this).id();
        return id.equals("description") || id.equals("detail.description");
    }
}
