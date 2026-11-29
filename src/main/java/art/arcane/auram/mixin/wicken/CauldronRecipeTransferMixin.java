package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.joefoxe.hexerei.container.MixingCauldronContainer;
import net.joefoxe.hexerei.tileentity.MixingCauldronTile;
import net.joefoxe.hexerei.util.message.RecipeToServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.function.Supplier;

@Mixin(value = RecipeToServer.class, remap = false)
abstract class CauldronRecipeTransferMixin {
    @WrapOperation(method = "lambda$consume$0", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/tileentity/MixingCauldronTile;setContents(Ljava/util/List;Lnet/minecraft/world/entity/player/Player;)V"))
    private static void wicken$rememberTransfer(MixingCauldronTile station, List<ItemStack> stacks, Player actor,
                                                 Operation<Void> original, Supplier<NetworkEvent.Context> context) {
        var sender = context.get().getSender();
        if (actor != null && actor == sender && sender.containerMenu instanceof MixingCauldronContainer menu
                && menu.tileEntity == station && menu.stillValid(sender)) {
            var before = WickenWorkstation.snapshot(station, 8);
            original.call(station, stacks, actor);
            WickenWorkstation.recordBatch(station, sender, before);
            return;
        }
        original.call(station, stacks, actor);
    }
}
