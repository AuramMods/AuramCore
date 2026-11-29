package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wayoftime.bloodmagic.common.tile.TileInventory;

@Mixin(TileInventory.class)
abstract class OfferingInventoryMixin {
    @Inject(method = "setItem", at = @At("HEAD"))
    private void auram$forgetReplacedOffering(int slot, ItemStack stack, CallbackInfo ci) {
        BloodMagicProgress.inputChanged((TileInventory) (Object) this, slot);
    }

    @Inject(method = "removeItem", at = @At("RETURN"))
    private void auram$forgetRemovedOffering(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        if (!cir.getReturnValue().isEmpty()) BloodMagicProgress.inputChanged((TileInventory) (Object) this, slot);
    }

    @Inject(method = {"clearContent", "m_6211_"}, at = @At("HEAD"), remap = false)
    private void auram$forgetClearedOfferings(CallbackInfo ci) {
        var tile = (TileInventory) (Object) this;
        BloodMagicProgress.inputChanged(tile, 0);
        BloodMagicProgress.inputChanged(tile, 1);
    }
}
