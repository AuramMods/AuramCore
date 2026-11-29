package art.arcane.auram.mixin.embers;

import art.arcane.auram.compat.embers.EmbersAdaptations;
import art.arcane.auram.compat.embers.EmbersProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.rekindled.embers.item.BlazingRayItem;
import com.rekindled.embers.item.CinderStaffItem;
import com.rekindled.embers.util.EmberInventoryUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({BlazingRayItem.class, CinderStaffItem.class})
public class WeaponChargeCostMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/rekindled/embers/util/EmberInventoryUtil;removeEmber(Lnet/minecraft/world/entity/player/Player;D)V"))
    private void auram$payChargeCost(Player actor, double cost, Operation<Void> original) {
        if (actor instanceof ServerPlayer player && EmbersProgress.active(player)) {
            double before = EmberInventoryUtil.getEmberTotal(player);
            original.call(actor, EmbersAdaptations.emberCost(player, cost, false));
            if (before > EmberInventoryUtil.getEmberTotal(player)) EmbersProgress.poweredUse(player, false);
        } else {
            original.call(actor, cost);
        }
    }
}
