package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralAdaptations;
import hellfirepvp.astralsorcery.common.recipe.infusion.ActiveInfusionRecipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ActiveInfusionRecipe.class, remap = false)
public abstract class InfusionDurationMixin {
    @Inject(method = "isFinished", at = @At("RETURN"), cancellable = true)
    private void auram$finishWithPrecision(Level level, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ() || !(level instanceof ServerLevel serverLevel)) return;
        var active = (ActiveInfusionRecipe) (Object) this;
        if (active.getPlayerId() == null) return;
        var recipe = active.getRecipe(level).orElse(null);
        if (recipe == null || active.getProgressTick() * 4L < recipe.getDuration() * 3L) return;
        var player = serverLevel.getServer().getPlayerList().getPlayer(active.getPlayerId());
        if (player != null && active.getProgressTick() >= AstralAdaptations.infusionDuration(player, recipe.getDuration())) {
            result.setReturnValue(true);
        }
    }
}
