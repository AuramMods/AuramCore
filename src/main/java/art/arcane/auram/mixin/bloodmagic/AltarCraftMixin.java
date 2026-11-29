package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.altar.BloodAltar;
import wayoftime.bloodmagic.common.tile.TileAltar;

@Mixin(value = BloodAltar.class, remap = false)
abstract class AltarCraftMixin {
    @WrapOperation(method = "updateAltar", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/common/tile/TileAltar;setItem(ILnet/minecraft/world/item/ItemStack;)V",
            remap = true))
    private void auram$awardAltarCraft(TileAltar altar, int slot, ItemStack output, Operation<Void> original) {
        var supplier = BloodMagicProgress.supplier(altar, slot);
        original.call(altar, slot, output);
        BloodMagicProgress.altarCraft(supplier, altar, output);
    }
}
