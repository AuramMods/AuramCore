package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.ToastAppearance;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.bivrik.fancytoasts.client.toast.FancyAdvancementToast", remap = false)
abstract class FancyAdvancementToastAppearanceMixin {
    @ModifyReturnValue(method = {"getWidth", "getHeight"}, at = @At("RETURN"))
    private int auram$compactAnchorBounds(int dimension) {
        return Math.round(dimension * ToastAppearance.SCALE);
    }

    @WrapMethod(method = "draw")
    private void auram$drawCompactToast(GuiGraphics graphics, Operation<Void> original) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.scale(ToastAppearance.SCALE, ToastAppearance.SCALE, 1.0F);
        try {
            original.call(graphics);
        } finally {
            pose.popPose();
        }
    }
}
