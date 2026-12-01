package art.arcane.auram.mixin.jade;

import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.OverlayPreference;
import art.arcane.auram.origin.AristocratTools;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import snownee.jade.overlay.TooltipRenderer;
import snownee.jade.overlay.WailaTickHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "snownee.jade.overlay.OverlayRenderer", remap = false)
abstract class JadeOverlayMixin {
    @Inject(method = "shouldShow()Z", at = @At("HEAD"), cancellable = true)
    private static void auram$requireJadeInsight(CallbackInfoReturnable<Boolean> result) {
        if (!auram$permitsJade(WailaTickHandler.instance().tooltipRenderer)) result.setReturnValue(false);
    }

    @Inject(method = "shouldShowImmediately(Lsnownee/jade/overlay/TooltipRenderer;)Z", at = @At("HEAD"), cancellable = true)
    private static void auram$requireImmediateJadeInsight(TooltipRenderer tooltip, CallbackInfoReturnable<Boolean> result) {
        if (!auram$permitsJade(tooltip)) result.setReturnValue(false);
    }

    private static boolean auram$permitsJade(TooltipRenderer tooltip) {
        var client = Minecraft.getInstance();
        if (ZeroDimension.contains(client.level)) return false;
        if (InsightVisibility.permits(OverlayPreference.JADE)) return true;
        return OriginNetwork.aristocratToolHints() && client.hitResult != null
                && client.hitResult.getType() == HitResult.Type.BLOCK
                && tooltip != null && !tooltip.getTooltip().get(AristocratTools.JADE_HINT).isEmpty();
    }
}
