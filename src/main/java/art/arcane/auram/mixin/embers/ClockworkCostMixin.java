package art.arcane.auram.mixin.embers;

import art.arcane.auram.compat.embers.EmbersAdaptations;
import art.arcane.auram.compat.embers.EmbersProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rekindled.embers.item.ClockworkToolItem;
import com.rekindled.embers.util.EmberInventoryUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClockworkToolItem.class)
public class ClockworkCostMixin {
    @WrapOperation(method = "inventoryTick", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/rekindled/embers/util/EmberInventoryUtil;removeEmber(Lnet/minecraft/world/entity/player/Player;D)V"))
    private void auram$payClockworkCost(Player actor, double cost, Operation<Void> original, ItemStack tool) {
        if (actor instanceof ServerPlayer player && EmbersProgress.active(player)
                && ((ClockworkToolItem) (Object) this).hasEmber(tool)) {
            double before = EmberInventoryUtil.getEmberTotal(player);
            original.call(actor, EmbersAdaptations.emberCost(player, cost, true));
            if (before > EmberInventoryUtil.getEmberTotal(player)) EmbersProgress.poweredUse(player, true);
        } else {
            original.call(actor, cost);
        }
    }
}
