package art.arcane.auram.mixin.tweak;

import art.arcane.auram.client.ToastAppearance;
import art.arcane.auramlaunch.client.TransitionSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.gui.components.toasts.Toast;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.toasts.ToastComponent$ToastInstance")
public abstract class ToastInstanceTransitionMixin {
    @Shadow @Final private Toast toast;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
    private void auram$positionCompactToast(PoseStack pose, float x, float y, float z, Operation<Void> original,
                                           @Local(argsOnly = true) int screenWidth) {
        if (!ToastAppearance.usesCompactLayout(toast)) {
            original.call(pose, x, y, z);
            return;
        }
        float scale = ToastAppearance.SCALE;
        // Scale the slide distance around the right screen edge inside vanilla's toast pose.
        original.call(pose, screenWidth + (x - screenWidth) * scale, y, z);
        pose.scale(scale, scale, 1.0F);
    }

    @ModifyReturnValue(method = "getVisibility", at = @At("RETURN"))
    private float auram$skipToastSlide(float visibility) {
        return TransitionSettings.INSTANCE.skipToastSlide() ? 1.0F : visibility;
    }
}
