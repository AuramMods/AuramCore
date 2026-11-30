package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.xp.XpAward;
import art.arcane.adapt.engine.player.ProgressEvents;
import art.arcane.adapt.engine.world.PlayerSkillLine;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlayerSkillLine.class, remap = false)
abstract class AdaptSkillUnlockXpMixin {
    @WrapOperation(method = "award", at = @At(value = "INVOKE", target =
            "Lart/arcane/adapt/engine/player/ProgressEvents;xp(Lart/arcane/adapt/platform/entity/PlayerRef;"
                    + "Ljava/lang/String;DLjava/lang/String;Lart/arcane/adapt/api/xp/XpAward$Kind;)D"))
    private double auram$unlockBeforeCreditingXp(PlayerRef player, String line, double amount, String source,
                                                XpAward.Kind kind, Operation<Double> awardEvent) {
        if (ZeroAdapt.suspended(player)) return 0D;
        double credited = awardEvent.call(player, line, amount, source, kind);
        if (Double.isFinite(credited) && credited > 0D && !AuramSkills.unlockForXp(player, ProgressEvents.lineSkill(line))) {
            return 0D;
        }
        return credited;
    }
}
