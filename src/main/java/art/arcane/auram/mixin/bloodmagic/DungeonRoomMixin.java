package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.common.tile.TileDungeonController;

@Mixin(value = TileDungeonController.class, remap = false)
abstract class DungeonRoomMixin {
    @WrapOperation(method = {"handleRequestForRoomPlacement", "handleRequestForPredesignatedRoomPlacement"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V", remap = true), require = 2)
    private void auram$creditUnlockedRoom(ItemStack key, int amount, Operation<Void> original,
                                         @Local(argsOnly = true) Player player) {
        var used = key.getItem();
        original.call(key, amount);
        BloodMagicProgress.openedRoom(player, used);
    }
}
