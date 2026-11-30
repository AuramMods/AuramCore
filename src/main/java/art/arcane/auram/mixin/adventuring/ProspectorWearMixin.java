package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringAdaptations;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(DiggerItem.class)
public abstract class ProspectorWearMixin {
    @WrapOperation(method = "mineBlock", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void auram$preserveProspectingPick(ItemStack stack, int wear, LivingEntity miner,
                                               Consumer<LivingEntity> onBreak, Operation<Void> original,
                                               @Local(argsOnly = true) BlockState state) {
        if (miner instanceof ServerPlayer player && AdventuringProgress.isOre(state)
                && stack.isCorrectToolForDrops(state) && AdventuringAdaptations.savesCharge(
                player, AdventuringAdaptations.Perk.PROSPECT, wear, player.getRandom())) return;
        original.call(stack, wear, miner, onBreak);
    }
}
