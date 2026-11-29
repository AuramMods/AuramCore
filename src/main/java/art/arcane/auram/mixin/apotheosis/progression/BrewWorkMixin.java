package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
abstract class BrewWorkMixin {
    @Inject(method = "onTake", at = @At("RETURN"))
    private void auram$tookBrew(Player player, ItemStack potion, CallbackInfo ci) {
        ApotheologyProgress.brewed(player, potion);
    }
}
