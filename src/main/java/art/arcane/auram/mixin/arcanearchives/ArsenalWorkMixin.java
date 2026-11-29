package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.arsenal.ArsenalGems;
import com.aranaira.arcanearchives.arsenal.GemCharge;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ArsenalGems.class)
abstract class ArsenalWorkMixin {
    @Inject(method = "spend", remap = false, at = @At("TAIL"))
    private static void auram$spentCharge(Player player, ArsenalGems.Source gem, int amount, CallbackInfo ci) {
        if (amount > 0 && !GemCharge.infinite(gem.stack())) ArchiveProgress.spentCharge(player, gem.stack());
    }
}
