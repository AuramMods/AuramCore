package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistAdaptations;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.items.ItemGoldFiber;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemGoldFiber.class)
abstract class BrilliantFiberMixin {
    @WrapOperation(method = {"useOn", "m_6225_"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void auram$grafted(ItemStack fiber, int count, Operation<Void> original, UseOnContext context) {
        var player = context.getPlayer();
        if (!NaturistAdaptations.savesCharge(player, NaturistAdaptations.Perk.GRAFT, count, context.getLevel().random))
            original.call(fiber, count);
        NaturistProgress.work(player, "gold/graft", 9, "grafting", 1, 12);
    }
}
