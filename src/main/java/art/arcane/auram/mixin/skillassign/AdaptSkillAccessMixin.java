package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.content.Skill;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.AuramSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "art.arcane.adapt.engine.skill.SkillRuntimeGuards", remap = false)
public abstract class AdaptSkillAccessMixin {
    @Inject(method = "hasUsePermission", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$requireAssignment(PlayerRef player, Skill<?> skill, CallbackInfoReturnable<Boolean> cir) {
        if (skill != null && !AuramSkills.permits(player, skill.getId())
                && !AuramSkills.checkingXpPermission(player, skill.getId())) cir.setReturnValue(false);
    }
}
