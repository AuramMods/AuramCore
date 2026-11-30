package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.content.Skill;
import art.arcane.adapt.engine.xp.XP;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.AuramSkills;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = XP.class, remap = false)
abstract class AdaptGameplayXpAccessMixin {
    @WrapOperation(method = "award(Lart/arcane/adapt/engine/world/AdaptPlayer;Lart/arcane/adapt/api/content/Skill;"
            + "Lart/arcane/adapt/api/xp/XpAward;)V", at = @At(value = "INVOKE", target =
            "Lart/arcane/adapt/engine/runtime/AdaptationGate;shouldSkipPlayer(Lart/arcane/adapt/platform/entity/PlayerRef;"
                    + "Lart/arcane/adapt/api/content/Skill;Z)Z"))
    private static boolean auram$checkNativeXpEligibility(PlayerRef player, Skill<?> skill, boolean hasAdaptPlayer,
                                                         Operation<Boolean> shouldSkip) {
        return AuramSkills.checkXpPermission(player, skill.getId(), () -> shouldSkip.call(player, skill, hasAdaptPlayer));
    }
}
