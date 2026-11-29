package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.shadowsoffire.apotheosis.adventure.socket.AddSocketsRecipe;
import dev.shadowsoffire.apotheosis.adventure.socket.SocketingRecipe;
import dev.shadowsoffire.apotheosis.adventure.socket.WithdrawalRecipe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SmithingMenu.class)
abstract class SmithingWorkMixin {
    @Shadow private SmithingRecipe selectedRecipe;

    @WrapMethod(method = "onTake")
    private void auram$paidSmithing(Player player, ItemStack result, Operation<Void> original) {
        SmithingRecipe recipe = selectedRecipe;
        original.call(player, result);
        if (recipe instanceof SocketingRecipe) ApotheologyProgress.smithing(player, "socket");
        else if (recipe instanceof WithdrawalRecipe) ApotheologyProgress.smithing(player, "withdraw");
        else if (recipe instanceof AddSocketsRecipe) ApotheologyProgress.smithing(player, "socket_space");
    }
}
