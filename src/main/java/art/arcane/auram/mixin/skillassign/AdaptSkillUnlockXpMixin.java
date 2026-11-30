package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.xp.XpAward;
import art.arcane.adapt.engine.notification.Notifier;
import art.arcane.adapt.engine.player.ProgressEvents;
import art.arcane.adapt.engine.world.PlayerSkillLine;
import art.arcane.adapt.engine.xp.XpEarnings;
import art.arcane.adapt.engine.xp.XpReceipt;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerSkillLine.class, remap = false)
abstract class AdaptSkillUnlockXpMixin {
    @Shadow public abstract String getLine();

    @Shadow private PlayerRef ownerPlayer() { throw new AssertionError(); }

    @Inject(method = "award", at = @At("HEAD"), cancellable = true)
    private void auram$skipZeroEarnings(Notifier notifier, XpAward award, double contextual, XpEarnings earnings,
                                        CallbackInfoReturnable<XpReceipt> cir) {
        if (ZeroAdapt.suspended(ownerPlayer())) {
            cir.setReturnValue(new XpReceipt(getLine(), award.source(), award.kind(), award.amount(),
                    0, 0, 0, 0, System.currentTimeMillis()));
        }
    }

    @WrapOperation(method = "award", at = @At(value = "INVOKE", target =
            "Lart/arcane/adapt/engine/player/ProgressEvents;xp(Lart/arcane/adapt/platform/entity/PlayerRef;"
                    + "Ljava/lang/String;DLjava/lang/String;Lart/arcane/adapt/api/xp/XpAward$Kind;)D"))
    private double auram$unlockBeforeCreditingXp(PlayerRef player, String line, double amount, String source,
                                                XpAward.Kind kind, Operation<Double> awardEvent) {
        double credited = awardEvent.call(player, line, amount, source, kind);
        if (Double.isFinite(credited) && credited > 0D && !AuramSkills.unlockForXp(player, ProgressEvents.lineSkill(line))) {
            return 0D;
        }
        return credited;
    }
}
