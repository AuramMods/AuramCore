package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.kit.KitScreen;
import art.arcane.auram.client.adapt.AdaptBookViewport;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = KitScreen.class, remap = false)
abstract class AdaptBookClipMixin {
    @WrapMethod(method = "render")
    private void auram$clipBookToViewport(UiDraw draw, int mouseX, int mouseY, float delta, Operation<Void> render) {
        if (!AdaptBookViewport.showsBook(this)) {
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
