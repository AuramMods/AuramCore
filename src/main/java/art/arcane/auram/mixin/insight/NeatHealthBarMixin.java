package art.arcane.auram.mixin.insight;

import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.InsightRanks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "vazkii.neat.HealthBarRenderer", remap = false)
abstract class NeatHealthBarMixin {
    @Inject(method = "hookRender", at = @At("HEAD"), cancellable = true)
    private static void auram$requireHealthInsight(CallbackInfo ci) {
        if (InsightVisibility.rank() < InsightRanks.HEALTH) ci.cancel();
    }

    @ModifyExpressionValue(method = "hookRender", at = @At(value = "INVOKE",
            target = "Lvazkii/neat/NeatConfig$ConfigAccess;showArmor()Z"))
    private static boolean auram$requireArmorInsight(boolean configured) {
        return configured && InsightVisibility.rank() >= InsightRanks.ARMOR;
    }

    @ModifyExpressionValue(method = "hookRender", at = {
            @At(value = "INVOKE", target = "Lvazkii/neat/NeatConfig$ConfigAccess;showAttributes()Z"),
            @At(value = "INVOKE", target = "Lvazkii/neat/NeatConfig$ConfigAccess;enableDebugInfo()Z")
    })
    private static boolean auram$requireFullInsight(boolean configured) {
        return configured && InsightVisibility.rank() >= InsightRanks.DETAILS;
    }
}
