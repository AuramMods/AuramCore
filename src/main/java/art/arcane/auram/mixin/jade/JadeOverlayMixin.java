package art.arcane.auram.mixin.jade;

import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.OverlayPreference;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "snownee.jade.overlay.OverlayRenderer", remap = false)
abstract class JadeOverlayMixin {
    // The immediate check also covers Jade's lingering tooltip after the normal visibility check.
    @Inject(method = {"shouldShow()Z", "shouldShowImmediately(Lsnownee/jade/overlay/TooltipRenderer;)Z"},
            at = @At("HEAD"), cancellable = true, require = 2)
    private static void auram$requireJadeInsight(CallbackInfoReturnable<Boolean> callback) {
        if (art.arcane.auram.origin.ZeroDimension.contains(net.minecraft.client.Minecraft.getInstance().level)
                || !InsightVisibility.permits(OverlayPreference.JADE)) callback.setReturnValue(false);
    }
}
