package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.KitScreen;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import art.arcane.auram.client.menu.AdaptBookLayer;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KitScreen.class, remap = false)
abstract class AdaptBookClipMixin {
    @Inject(method = "openOffset", at = @At("HEAD"), cancellable = true)
    private void auram$keepBookAtItsViewport(CallbackInfoReturnable<Integer> result) {
        if (AdaptBookViewport.showsBook(this)) result.setReturnValue(0);
    }

    @WrapMethod(method = "render")
    private void auram$clipBookToViewport(UiDraw draw, int mouseX, int mouseY, float delta, Operation<Void> render) {
        if (!AdaptBookViewport.showsBook(this) || AdaptBookLayer.capturing()) {
            render.call(draw, mouseX, mouseY, delta);
            return;
        }
        var viewport = AdaptBookViewport.bounds(draw.width(), draw.height());
        draw.pushScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());
        try {
            render.call(draw, mouseX, mouseY, delta);
        } finally {
            draw.popScissor();
        }
    }
}
