package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.api.insight.InsightView;
import art.arcane.adapt.api.text.Text;
import art.arcane.adapt.content.adaptation.discovery.DiscoveryInsight;
import art.arcane.adapt.content.adaptation.discovery.InsightTier;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.InsightRanks;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DiscoveryInsight.class, remap = false)
abstract class DiscoveryInsightMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$describeInsightRanks(CallbackInfo ci) {
        ((DiscoveryInsight) (Object) this).setDescriptionText(Text.key("auram.insight.description"));
    }

    @WrapOperation(method = "updateHudOwned", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/content/adaptation/discovery/InsightTier;of(DZ)Lart/arcane/adapt/content/adaptation/discovery/InsightTier;"))
    private InsightTier auram$unlockAllCreatureStats(double levelPercent, boolean fullDetails,
                                                    Operation<InsightTier> original, @Local int rank) {
        InsightTier tier = original.call(levelPercent, fullDetails);
        if (!fullDetails || rank < InsightRanks.DETAILS || tier.defenses()) return tier;
        return new InsightTier(true, true, true, tier.marks());
    }

    @WrapOperation(method = "acceptInspectionOwned", at = @At(value = "INVOKE",
            target = "Lart/arcane/adapt/content/adaptation/discovery/DiscoveryInsight$Inspection;view()Lart/arcane/adapt/api/insight/InsightView;"))
    private InsightView auram$limitInspection(@Coerce Object inspection, Operation<InsightView> original,
                                             @Local(argsOnly = true) PlayerRef owner) {
        InsightView view = original.call(inspection);
        int rank = ((DiscoveryInsight) (Object) this).getActiveLevel(owner);
        if (rank >= InsightRanks.DETAILS) return view;
        return InsightView.builder(view.entityId(), view.typeId(), view.kind())
                .name(view.name())
                .health(view.health(), view.maxHealth())
                .absorption(view.absorption())
                .armor(rank >= InsightRanks.ARMOR ? view.armor() : 0D)
                .build();
    }
}
