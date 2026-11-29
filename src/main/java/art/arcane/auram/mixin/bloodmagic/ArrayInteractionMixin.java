package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.common.block.BlockAlchemyArray;
import wayoftime.bloodmagic.common.tile.TileInventory;

@Mixin(BlockAlchemyArray.class)
abstract class ArrayInteractionMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE", remap = false,
            target = "Lwayoftime/bloodmagic/util/Utils;insertItemToTile(Lwayoftime/bloodmagic/common/tile/TileInventory;Lnet/minecraft/world/entity/player/Player;I)Z"))
    private boolean auram$rememberArrayInput(TileInventory tile, Player player, int slot, Operation<Boolean> original) {
        boolean inserted = original.call(tile, player, slot);
        if (inserted) BloodMagicProgress.supplied(tile, player, slot);
        return inserted;
    }
}
