package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.content.Adaptation;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.compat.adapt.AuramSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "art.arcane.adapt.engine.adaptation.AdaptationRuntimeGuards", remap = false)
public abstract class AdaptAbilitySkillAccessMixin {
    @Inject(method = "hasUsePermission", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$requireAssignment(Adaptation<?> ability, PlayerRef player, Adaptation<?> permissionSource,
                                                 CallbackInfoReturnable<Boolean> cir) {
        if (ability != null && !AuramSkills.permits(player, ability.getSkillId())) cir.setReturnValue(false);
    }
}
