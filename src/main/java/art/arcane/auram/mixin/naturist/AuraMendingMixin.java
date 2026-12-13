package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.api.aura.container.IAuraContainer;
import de.ellpeck.naturesaura.api.aura.item.IAuraRecharge;
import de.ellpeck.naturesaura.items.ItemAuraCache;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ItemAuraCache.class, remap = false)
abstract class AuraMendingMixin {
    @WrapOperation(method = {"inventoryTick", "m_6883_"}, at = @At(value = "INVOKE", remap = false, target =
            "Lde/ellpeck/naturesaura/api/aura/item/IAuraRecharge;rechargeFromContainer(Lde/ellpeck/naturesaura/api/aura/container/IAuraContainer;IIZ)Z"))
    private boolean auram$paidRecharge(IAuraRecharge item, IAuraContainer source, int cacheSlot, int targetSlot, boolean selected,
                                       Operation<Boolean> original, ItemStack cache, Level level, Entity actor, int slot, boolean held) {
        boolean repaired = original.call(item, source, cacheSlot, targetSlot, selected);
        if (repaired && actor instanceof Player player) NaturistProgress.work(player, "storage/mended", 11, "mending", 1, 12);
        return repaired;
    }

    @WrapOperation(method = {"inventoryTick", "m_6883_"}, at = @At(value = "INVOKE", remap = false, target =
            "Lde/ellpeck/naturesaura/Helper;rechargeAuraItem(Lnet/minecraft/world/item/ItemStack;Lde/ellpeck/naturesaura/api/aura/container/IAuraContainer;I)Z"))
    private boolean auram$paidEnchantedRepair(ItemStack item, IAuraContainer source, int cost, Operation<Boolean> original,
                                              ItemStack cache, Level level, Entity actor, int slot, boolean held) {
        boolean repaired = original.call(item, source, cost);
        if (repaired && actor instanceof Player player) NaturistProgress.work(player, "storage/mended", 11, "mending", 1, 12);
        return repaired;
    }
}
