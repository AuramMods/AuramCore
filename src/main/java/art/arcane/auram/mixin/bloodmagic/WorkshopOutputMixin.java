package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import wayoftime.bloodmagic.common.container.tile.ContainerAlchemicalReactionChamber;
import wayoftime.bloodmagic.common.container.tile.ContainerSoulForge;
import wayoftime.bloodmagic.common.tile.TileAlchemicalReactionChamber;
import wayoftime.bloodmagic.common.tile.TileInventory;
import wayoftime.bloodmagic.common.tile.TileSoulForge;

@Mixin(AbstractContainerMenu.class)
abstract class WorkshopOutputMixin {
    @WrapMethod(method = "clicked")
    private void auram$creditWorkshopOutput(int slot, int button, ClickType click, Player player, Operation<Void> original) {
        if (slot == 5 && (Object) this instanceof ContainerSoulForge menu && menu.tileForge instanceof TileSoulForge forge) {
            auram$collect(forge, TileSoulForge.outputSlot, slot, button, click, player, original);
        } else if (slot >= 1 && slot <= TileAlchemicalReactionChamber.NUM_OUTPUTS
                && (Object) this instanceof ContainerAlchemicalReactionChamber menu && menu.tileARC != null) {
            auram$collect(menu.tileARC, TileAlchemicalReactionChamber.OUTPUT_SLOT + slot - 1, slot, button, click, player, original);
        } else {
            original.call(slot, button, click, player);
        }
    }

    @org.spongepowered.asm.mixin.Unique
    private static void auram$collect(TileInventory tile, int outputSlot, int slot, int button,
                                      ClickType click, Player player, Operation<Void> original) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) {
            original.call(slot, button, click, player);
            return;
        }
        var output = tile.getItem(outputSlot).copy();
        original.call(slot, button, click, player);
        BloodMagicProgress.collectedWorkshopOutput(player, tile, outputSlot, output);
    }
}
