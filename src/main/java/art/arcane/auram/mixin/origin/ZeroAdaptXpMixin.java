package art.arcane.auram.mixin.origin;

import art.arcane.adapt.api.content.Skill;
import art.arcane.adapt.api.xp.XpAward;
import art.arcane.adapt.engine.world.AdaptPlayer;
import art.arcane.adapt.engine.xp.XP;
import art.arcane.auram.compat.adapt.ZeroAdapt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = XP.class, remap = false)
abstract class ZeroAdaptXpMixin {
    @Inject(method = "award(Lart/arcane/adapt/engine/world/AdaptPlayer;Lart/arcane/adapt/api/content/Skill;Lart/arcane/adapt/api/xp/XpAward;)V",
            at = @At("HEAD"), cancellable = true)
    private static void auram$suspendXp(AdaptPlayer player, Skill<?> skill, XpAward award, CallbackInfo ci) {
        if (player != null && ZeroAdapt.suspended(player.getPlayer())) ci.cancel();
    }
}
