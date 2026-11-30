package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.engine.world.AdaptPlayer;
import art.arcane.adapt.engine.world.PlayerSkillLine;
import art.arcane.adapt.engine.xp.XP;
import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.auram.compat.adapt.AdaptKnowledgeNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PlayerSkillLine.class, remap = false)
abstract class AdaptKnowledgeGrantMixin {
    @Shadow private AdaptPlayer runtimeOwner;

    @Inject(method = "grantKnowledge", at = @At("RETURN"))
    private void auram$publishCreditedKnowledge(long requested, CallbackInfoReturnable<Long> ci) {
        long credited = ci.getReturnValueJ();
        if (credited <= 0 || runtimeOwner == null || !runtimeOwner.isRuntimeReady()
                || !(runtimeOwner.getPlayer() instanceof ModPlayerRef player) || !player.isOnline()) return;
        var line = (PlayerSkillLine) (Object) this;
        double absoluteLevel = XP.getLevelForXp(line.getXp() + line.getPooledXp());
        int level = (int) Math.floor(absoluteLevel);
        AdaptKnowledgeNetwork.send(player.handle(), new AdaptKnowledgeNetwork.Gain(line.getLine(), credited,
                level, absoluteLevel - level));
    }
}
