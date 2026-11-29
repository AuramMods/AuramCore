package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.hud.HudEditorScreen;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.auram.client.adapt.AdaptDarkRendering;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = HudEditorScreen.class, remap = false)
abstract class AdaptHudColorsMixin {
    @WrapMethod(method = "render")
    private void auram$drawNativeHudEditor(UiDraw draw, int mouseX, int mouseY, float delta, Operation<Void> original) {
        AdaptDarkRendering.draw(() -> original.call(draw, mouseX, mouseY, delta));
    }
}
