package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.TransitionSettings;
import art.arcane.auram.client.launch.ClientLoadingProgress;
import art.arcane.auram.client.launch.LaunchProgress;
import art.arcane.auram.client.launch.LaunchSplashBar;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayTransitionMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private long fadeOutStart;
    @Unique private boolean auram$launchSplash;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$identifyLaunchSplash(Minecraft client, ReloadInstance reload,
                                           Consumer<Optional<Throwable>> onFinish, boolean fadeIn, CallbackInfo ci) {
        auram$launchSplash = !fadeIn && LaunchProgress.collecting();
        if (auram$launchSplash) LaunchProgress.handOffSplash();
    }

    @ModifyExpressionValue(method = "render", at = @At(value = "FIELD",
            target = "Lnet/minecraft/client/gui/screens/LoadingOverlay;fadeIn:Z"))
    private boolean auram$skipFadeIn(boolean fadeIn) {
        return fadeIn && !TransitionSettings.INSTANCE.skipSplashFade();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void auram$removeFinishedOverlay(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                             CallbackInfo callback) {
        if (TransitionSettings.INSTANCE.skipSplashFade() && fadeOutStart != -1L
                && minecraft.getOverlay() == (Object) this) {
            minecraft.setOverlay(null);
        } else if (auram$launchSplash && minecraft.getOverlay() == (Object) this) {
            var window = minecraft.getWindow();
            int bottom = window.getGuiScaledHeight();
            LaunchSplashBar.draw(graphics, window.getGuiScaledWidth(), bottom - 1, bottom, 255);
        } else {
            ClientLoadingProgress.draw(graphics);
        }
    }
}
