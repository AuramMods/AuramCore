package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudLayout;
import art.arcane.adapt.client.hud.HudRenderer;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.auram.client.adapt.AdaptDarkRendering;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = HudRenderer.class, remap = false)
abstract class AdaptHudRendererMixin {
    @WrapMethod(method = "draw")
    private void auram$drawNativeHud(UiDraw draw, HudLayout layout, boolean editing, Operation<Void> original) {
        AdaptDarkRendering.draw(() -> original.call(draw, layout, editing));
    }
}
