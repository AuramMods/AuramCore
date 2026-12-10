package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.emc.EmcEconomy;
import moze_intel.projecte.gameObjs.items.ItemPE;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** EMC that ProjectE items spend, in internal units: stock cost × v(diamond)/8192 × the item cost multiplier. */
@Mixin(value = ItemPE.class, remap = false)
abstract class ItemCostMixin {
    @ModifyVariable(method = "consumeFuel", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static long auram$scaledCost(long amount) {
        return EmcEconomy.scaledLong(amount, () -> AuramConfig.SERVER.itemCostMultiplier.get());
    }
}
