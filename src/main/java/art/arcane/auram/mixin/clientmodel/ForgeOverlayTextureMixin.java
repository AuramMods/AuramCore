package art.arcane.auram.mixin.clientmodel;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.client.loading.ForgeLoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ForgeLoadingOverlay.class)
abstract class ForgeOverlayTextureMixin {
    @Inject(method = "render", at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraftforge/fml/earlydisplay/DisplayWindow;close()V"))
    private void auram$clearReleasedFramebuffer(GuiGraphics graphics, int mouseX, int mouseY,
                                                 float partialTick, CallbackInfo callback) {
        // Forge drew the loading framebuffer through shader slot 0. Its texture dies with the overlay.
        RenderSystem.setShaderTexture(0, 0);
    }
}
