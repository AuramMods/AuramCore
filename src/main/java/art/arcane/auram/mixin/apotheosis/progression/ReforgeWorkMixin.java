package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.shadowsoffire.apotheosis.adventure.affix.reforging.ReforgingMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ReforgingMenu.ReforgingResultSlot.class, remap = false)
abstract class ReforgeWorkMixin {
    @WrapMethod(method = "onTake", remap = true)
    private void auram$paidReforge(Player player, ItemStack stack, Operation<Void> original) {
        if (!(player.containerMenu instanceof ReforgingMenu menu)) {
            original.call(player, stack);
            return;
        }
        var rarity = menu.getRarity();
        boolean hadInput = menu.getSlot(0).hasItem();
        original.call(player, stack);
        if (rarity != null && hadInput && !menu.getSlot(0).hasItem()) ApotheologyProgress.reforged(player, rarity);
    }
}
