package art.arcane.auram.smoke.mixin;

import art.arcane.auram.smoke.VoxyEditSmoke;
import java.util.Collection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "me.cortex.voxy.common.config.section.LodSectionStorage", remap = false)
abstract class VoxyCommitProbeMixin {
    @Inject(method = "commitColumn", at = @At("RETURN"), remap = false)
    private void recordCommit(long column, Collection<?> sections, CallbackInfo callback) {
        VoxyEditSmoke.commit(column, sections.size());
    }
}
