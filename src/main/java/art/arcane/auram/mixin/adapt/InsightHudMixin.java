package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.api.insight.InsightBond;
import art.arcane.adapt.client.insight.InsightHud;
import art.arcane.adapt.client.protocol.ServerFrame.InsightTarget;
import art.arcane.auram.client.adapt.InsightVisibility;
import art.arcane.auram.compat.adapt.InsightRanks;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(value = InsightHud.class, remap = false)
abstract class InsightHudMixin {
    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightState;active()Z"))
    private boolean auram$requireInsight(boolean active) {
        return active && InsightVisibility.rank() >= InsightRanks.HEALTH;
    }

    @ModifyExpressionValue(method = "draw", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/client/insight/InsightSettings;showMarks()Z"))
    private boolean auram$hideStaleMarks(boolean configured) {
        return configured && InsightVisibility.rank() >= InsightRanks.DETAILS;
    }

    @ModifyVariable(method = "drawTarget", at = @At("HEAD"), argsOnly = true)
    private InsightTarget auram$limitTargetDetails(InsightTarget view) {
        int rank = InsightVisibility.rank();
        if (rank >= InsightRanks.DETAILS || (rank >= InsightRanks.ARMOR || view.armor() == 0D)
                && view.bond() == InsightBond.NONE && view.tags().isEmpty()
                && view.stats().isEmpty() && view.effects().isEmpty()) return view;
        // Older servers still send the original Insight fields at ranks I and II.
        return new InsightTarget(view.entityId(), view.typeId(), view.name(), view.kind(),
                view.health(), view.maxHealth(), view.absorption(),
                rank >= InsightRanks.ARMOR ? view.armor() : 0D, InsightBond.NONE, "",
                List.of(), List.of(), List.of());
    }
}
