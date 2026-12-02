package art.arcane.auram.mixin.controls;

import art.arcane.auram.client.menu.AuramMenu;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class ControlsKeyboardMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void auram$captureBeforeVanillaShortcuts(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow() && minecraft.getOverlay() == null
                && AuramMenu.captureInputKey(minecraft.screen, key, scan, action, modifiers)) ci.cancel();
    }
}
