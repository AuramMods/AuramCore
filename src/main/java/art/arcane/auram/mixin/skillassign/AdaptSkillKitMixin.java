package art.arcane.auram.mixin.skillassign;

import art.arcane.adapt.api.content.SimpleSkill;
import art.arcane.adapt.engine.bridge.ComponentBuilder;
import art.arcane.adapt.engine.skill.SkillHost;
import art.arcane.auram.compat.adapt.AuramSkills;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ComponentBuilder.class, remap = false)
public abstract class AdaptSkillKitMixin {
    @Inject(method = "buildKit", at = @At("HEAD"), cancellable = true, require = 1)
    private static void auram$omitDefaultKit(SkillHost host, SimpleSkill<?> skill, CallbackInfo ci) {
        // An unspecified kit ordinarily generates a set of mutation abilities.
        if (AuramSkills.isManaged(skill.getId().toString())) ci.cancel();
    }
}
