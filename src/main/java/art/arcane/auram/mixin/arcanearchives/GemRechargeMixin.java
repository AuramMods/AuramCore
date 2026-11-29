package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.arsenal.ArsenalGems;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.aranaira.arcanearchives.arsenal.GemRecharge")
abstract class GemRechargeMixin {
    @Inject(method = "recharge", remap = false, at = @At("RETURN"))
    private static void auram$recharge(Player actor, ArsenalGems.Source gem, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) ArchiveProgress.recharged(actor);
    }
}
