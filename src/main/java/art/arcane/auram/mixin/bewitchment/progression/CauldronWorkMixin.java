package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.block.WitchCauldronBlock", remap = false)
abstract class CauldronWorkMixin {
    @WrapOperation(method = "m_6227_", at = @At(value = "INVOKE", ordinal = 2,
            target = "Lmoriyashiine/bewitchment/common/misc/BWUtil;addItemToInventoryAndConsume(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$bottled(Player player, InteractionHand hand, ItemStack output, Operation<Void> give) {
        WickedAdaptations.preservePositiveBrew(player, output);
        ItemStack bottled = output.copy();
        give.call(player, hand, output);
        WickedProgress.bottled(player, bottled);
    }
}
