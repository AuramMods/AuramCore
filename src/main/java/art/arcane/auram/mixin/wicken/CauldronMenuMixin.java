package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.joefoxe.hexerei.container.MixingCauldronContainer;
import net.joefoxe.hexerei.tileentity.MixingCauldronTile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class CauldronMenuMixin {
    @WrapMethod(method = "doClick")
    private void wicken$manualInput(int slot, int button, ClickType click, Player player, Operation<Void> original) {
        if (player instanceof ServerPlayer
                && (Object) this instanceof MixingCauldronContainer menu
                && menu.tileEntity instanceof MixingCauldronTile station) {
            var before = WickenWorkstation.snapshot(station, 8);
            original.call(slot, button, click, player);
            WickenWorkstation.recordBatch(station, player, before);
            return;
        }
        original.call(slot, button, click, player);
    }
}
