package art.arcane.auram.mixin.origin;

import art.arcane.auram.client.menu.AuramMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ZeroPauseBackgroundMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void auram$blurZeroSky(GuiGraphics graphics, CallbackInfo ci) {
        if (AuramMenu.renderZeroSystemBackground((Screen) (Object) this, graphics)) ci.cancel();
    }
}
