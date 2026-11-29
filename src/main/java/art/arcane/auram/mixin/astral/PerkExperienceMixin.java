package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralAdaptations;
import hellfirepvp.astralsorcery.common.research.ResearchHelper;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ResearchHelper.class, remap = false)
public abstract class PerkExperienceMixin {
    @ModifyVariable(method = "addPerkExp", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static double auram$starlitExperience(double experience, ServerPlayer player) {
        return AstralAdaptations.nightPerkExperience(player, experience);
    }
}
