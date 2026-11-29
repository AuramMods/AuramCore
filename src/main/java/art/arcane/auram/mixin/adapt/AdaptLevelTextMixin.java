package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.auram.client.adapt.AdaptBookText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "art.arcane.adapt.client.screen.AdaptationScreen$StatsBox", remap = false)
abstract class AdaptLevelTextMixin {
    @WrapOperation(method = "lineHeight", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedHeight(Ljava/lang/String;I)I"))
    private static int auram$measureLevelText(UiDraw draw, String text, int width, Operation<Integer> height) {
        return AdaptBookText.scaledHeight(height.call(draw, text, AdaptBookText.wrapWidth(width)));
    }

    @WrapOperation(method = "paintText", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedText(Ljava/lang/String;IIIIZ)I"))
    private int auram$drawLevelText(UiDraw draw, String text, int x, int y, int width, int color, boolean shadow,
                                   Operation<Integer> wrappedText) {
        return AdaptBookText.draw(draw, text, x, y, width, color, shadow);
    }
}
