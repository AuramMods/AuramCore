package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.AristocratProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class AristocratHarvestMixin {
    @Inject(method = "blockActionRestricted", at = @At("HEAD"), cancellable = true)
    private void auram$permitPeyoteHarvest(Level level, BlockPos pos, GameType mode, CallbackInfoReturnable<Boolean> result) {
        if (mode == GameType.ADVENTURE && AristocratProgress.mayHarvestPeyote((Player) (Object) this, level.getBlockState(pos))) {
            result.setReturnValue(false);
        }
    }
}
