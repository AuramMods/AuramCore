package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.launch.LaunchProgress;
import art.arcane.auram.client.launch.LaunchSplashBar;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.loading.ForgeLoadingOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForgeLoadingOverlay.class, remap = false)
abstract class ForgeLaunchSplashMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow private long fadeOutStart;

    @Inject(method = {"render", "m_88315_"}, at = @At("HEAD"))
    private void auram$takeOverSplash(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        LaunchProgress.handOffSplash();
    }

    @Inject(method = {"render", "m_88315_"}, at = @At("RETURN"))
    private void auram$drawLaunchBar(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (minecraft.getOverlay() != (Object) this) return;
        long fadeMillis = fadeOutStart < 0 ? 0 : Math.max(0, Util.getMillis() - fadeOutStart - 1000);
        int alpha = Math.max(0, 255 - (int) (fadeMillis * 255 / 1000));
        var window = minecraft.getWindow();
        // Forge leaves a bottom-up projection in framebuffer pixels after drawing its splash.
        LaunchSplashBar.draw(graphics, window.getWidth(), 0, Math.min(2, window.getHeight()), alpha);
    }
}
