package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "net.mcreator.terramity.procedures.GnomeRightClickedOnEntityProcedure",
        "net.mcreator.terramity.procedures.PinkFairyRightClickedOnEntityProcedure"
}, remap = false)
public abstract class ExpeditionReceiptsMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraftforge/items/ItemHandlerHelper;giveItemToPlayer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V"))
    private static void auram$receiptForCompletedExchange(Player player, ItemStack output, Operation<Void> original) {
        var key = BuiltInRegistries.ITEM.getKey(output.getItem());
        original.call(player, output);
        if (AdventuringProgress.id("red_gnome_hat_helmet").equals(key))
            AdventuringProgress.work(player, "barter/red_hat", 14, "bartering", 1, 10);
        if (AdventuringProgress.id("pink_fairy_bottle").equals(key))
            AdventuringProgress.work(player, "fairy/captured", 12, "fairies", 1, 12);
    }
}
