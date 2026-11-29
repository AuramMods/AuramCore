package art.arcane.auram.mixin.menu;

import art.arcane.auram.client.menu.AdaptBookLayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(GuiGraphics.class)
abstract class AdaptBookScissorMixin {
    @ModifyArg(method = "enableScissor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics$ScissorStack;push(Lnet/minecraft/client/gui/navigation/ScreenRectangle;)Lnet/minecraft/client/gui/navigation/ScreenRectangle;"))
    private ScreenRectangle auram$scaleBookNestedClip(ScreenRectangle rect) {
        return AdaptBookLayer.transformScissor(rect);
    }
}
