package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenProgress;
import net.joefoxe.hexerei.block.custom.MixingCauldron;
import net.joefoxe.hexerei.tileentity.MixingCauldronTile;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MixingCauldron.class, remap = false)
abstract class CauldronBottlingMixin {
    @Inject(method = "emptyToItem", at = @At("RETURN"))
    private void wicken$bottled(MixingCauldronTile station, Level level, Player actor, InteractionHand hand,
                                ItemStack input, FluidStack paid, ItemStack output,
                                CallbackInfoReturnable<InteractionResult> ci) {
        if (!level.isClientSide && paid.getAmount() > 0 && ci.getReturnValue().consumesAction()) {
            WickenProgress.product(actor, "decant", output, 9);
        }
    }
}
