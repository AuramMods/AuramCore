package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.client.ui.MinecraftUiScreen;
import art.arcane.adapt.client.ui.UiDraw;
import art.arcane.adapt.client.ui.UiScreen;
import art.arcane.auram.client.menu.AdaptBookMotion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MinecraftUiScreen.class, remap = false)
abstract class AdaptBookScreenMixin {
    // Adapt ships the Forge name directly. Also accept the mapped name in development.
    @WrapOperation(method = {"m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V"}, at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/ui/UiScreen;render(Lart/arcane/adapt/client/ui/UiDraw;IIF)V"))
    private void auram$drawBookTransition(UiScreen content, UiDraw draw, int mouseX, int mouseY, float delta,
                                        Operation<Void> render, @Local(argsOnly = true) GuiGraphics graphics) {
        AdaptBookMotion.drawOpening((Screen) (Object) this, graphics,
                () -> render.call(content, draw, mouseX, mouseY, delta),
                () -> render.call(content, draw, -1, -1, delta));
    }
}
