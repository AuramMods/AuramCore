package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.Label;
import art.arcane.auram.client.adapt.AdaptBookText;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Label.class, remap = false)
abstract class AdaptSkillGuideTextMixin {
    @WrapOperation(method = "preferredHeight", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedHeight(Ljava/lang/String;I)I"))
    private int auram$measureGuideBody(UiDraw draw, String text, int width, Operation<Integer> height) {
        if (!auram$isGuideBody()) return height.call(draw, text, width);
        return AdaptBookText.scaledHeight(height.call(draw, text, AdaptBookText.wrapWidth(width)));
    }

    @WrapOperation(method = "paint", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiDraw;wrappedText(Ljava/lang/String;IIIIZ)I"))
    private int auram$drawGuideBody(UiDraw draw, String text, int x, int y, int width, int color, boolean shadow,
                                   Operation<Integer> wrappedText) {
        if (!auram$isGuideBody()) return wrappedText.call(draw, text, x, y, width, color, shadow);
        int available = ((Label) (Object) this).bounds().width();
        return AdaptBookText.draw(draw, text, x, y, available, color, shadow);
    }

    @Unique
    private boolean auram$isGuideBody() {
        String id = ((Label) (Object) this).id();
        return id.equals("guide.description") || id.startsWith("guide.line:");
    }
}
