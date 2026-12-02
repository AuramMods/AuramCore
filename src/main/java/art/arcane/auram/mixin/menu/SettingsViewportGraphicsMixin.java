package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.SettingsViewport;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GuiGraphics.class)
abstract class SettingsViewportGraphicsMixin {
    @WrapMethod(method = "enableScissor")
    private void auram$translateSettingsScissor(int left, int top, int right, int bottom, Operation<Void> original) {
        var viewport = SettingsViewport.rendering((GuiGraphics) (Object) this);
        if (viewport == null) original.call(left, top, right, bottom);
        else original.call(viewport.screenX(left), viewport.screenY(top),
                viewport.screenX(right), viewport.screenY(bottom));
    }

    @Inject(method = "guiWidth", at = @At("HEAD"), cancellable = true)
    private void auram$settingsTooltipWidth(CallbackInfoReturnable<Integer> result) {
        var viewport = SettingsViewport.rendering((GuiGraphics) (Object) this);
        if (viewport != null) result.setReturnValue(viewport.nativeWidth());
    }

    @Inject(method = "guiHeight", at = @At("HEAD"), cancellable = true)
    private void auram$settingsTooltipHeight(CallbackInfoReturnable<Integer> result) {
        var viewport = SettingsViewport.rendering((GuiGraphics) (Object) this);
        if (viewport != null) result.setReturnValue(viewport.nativeHeight());
    }
}
