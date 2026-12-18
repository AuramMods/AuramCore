package art.arcane.auram.mixin.origin;

import art.arcane.auram.client.menu.AuramMenu;
import art.arcane.auram.client.origin.OriginClient;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class ZeroKeyboardMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private long debugCrashKeyTime;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void auram$allowOnlyEscape(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
        if (AuramMenu.allowsSettingsInput(minecraft.screen)) return;
        if (!ZeroDimension.contains(minecraft.level)) {
            if (action == GLFW.GLFW_PRESS && window == minecraft.getWindow().getWindow()) {
                OriginClient.movementKey(minecraft, key, scan);
            }
            return;
        }
        ci.cancel();
        debugCrashKeyTime = -1;
        if (key != GLFW.GLFW_KEY_ESCAPE || action != GLFW.GLFW_PRESS
                || window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        var screen = minecraft.screen;
        if (screen == null) {
            minecraft.pauseGame(false);
        } else if (!(screen instanceof PauseScreen) || !AuramMenu.isSystem(screen) || !OriginClient.resumePicker(minecraft)) {
            // The custom System screen handles its section before returning to the picker.
            screen.keyPressed(key, scan, 0);
        }
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void auram$blockCharacterInput(CallbackInfo ci) {
        if (ZeroDimension.contains(minecraft.level) && !AuramMenu.allowsSettingsInput(minecraft.screen)) ci.cancel();
    }
}
