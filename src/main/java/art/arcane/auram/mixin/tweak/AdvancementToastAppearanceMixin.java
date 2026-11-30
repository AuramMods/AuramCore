package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.ToastAppearance;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AdvancementToast.class)
abstract class AdvancementToastAppearanceMixin {
    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIIIII)V"))
    private void auram$drawDarkBackground(GuiGraphics graphics, ResourceLocation texture,
                                          int x, int y, int u, int v, int width, int height, Operation<Void> original) {
        ToastAppearance.drawBackground(graphics, x, y, width, height);
    }
}
