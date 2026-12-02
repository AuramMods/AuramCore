package art.arcane.auram.mixin.menu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
abstract class BlackDirtBackgroundMixin {
    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void auram$replaceDirt(ResourceLocation texture, int left, int right, int top, int bottom, int z,
                                   float u0, float u1, float v0, float v1, CallbackInfo ci) {
        auram$drawBlackDirt(texture, left, right, top, bottom, z, ci);
    }

    @Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void auram$replaceTintedDirt(ResourceLocation texture, int left, int right, int top, int bottom, int z,
                                         float u0, float u1, float v0, float v1, float red, float green,
                                         float blue, float alpha, CallbackInfo ci) {
        auram$drawBlackDirt(texture, left, right, top, bottom, z, ci);
    }

    @Unique
    private void auram$drawBlackDirt(ResourceLocation texture, int left, int right, int top, int bottom, int z,
                                     CallbackInfo ci) {
        if (!Screen.BACKGROUND_LOCATION.equals(texture)) return;
        GuiGraphics graphics = (GuiGraphics) (Object) this;
        graphics.fill(left, top, right, bottom, z, 0xff000000);
        // Like the original blit, draw immediately before later widgets or direct GL draws.
        graphics.flush();
        ci.cancel();
    }
}
