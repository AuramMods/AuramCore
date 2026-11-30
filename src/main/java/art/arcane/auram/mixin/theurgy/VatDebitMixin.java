package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyAdaptations;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.digestionvat.DigestionCraftingBehaviour;
import com.klikli_dev.theurgy.content.apparatus.fermentationvat.FermentationCraftingBehaviour;
import com.klikli_dev.theurgy.content.apparatus.liquefactioncauldron.LiquefactionCraftingBehaviour;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = {LiquefactionCraftingBehaviour.class, FermentationCraftingBehaviour.class, DigestionCraftingBehaviour.class}, remap = false)
abstract class VatDebitMixin {
    @ModifyArg(method = "craft", index = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;drain(ILnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/minecraftforge/fluids/FluidStack;"))
    private int auram$reducePaidFluid(int stock, IFluidHandler.FluidAction action) {
        if (action.simulate()) return stock;
        var owner = TheurgyProgress.operator(((CraftingBehaviourAccess) this).auram$theurgyBlockEntity());
        var perk = (Object) this instanceof LiquefactionCraftingBehaviour
                ? TheurgyAdaptations.Perk.SOLVENT : TheurgyAdaptations.Perk.VATS;
        return TheurgyAdaptations.reduce(stock, TheurgyAdaptations.benefit(owner, perk));
    }
}
