package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyAdaptations;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.reformationarray.ReformationArrayCraftingBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = ReformationArrayCraftingBehaviour.class, remap = false)
abstract class ArrayDebitMixin {
    @ModifyArg(method = "craft", index = 0, at = @At(value = "INVOKE",
            target = "Lcom/klikli_dev/theurgy/content/capability/MercuryFluxStorage;extractEnergy(IZ)I"))
    private int auram$reducePaidFlux(int stock, boolean simulate) {
        if (simulate) return stock;
        var owner = TheurgyProgress.operator(((CraftingBehaviourAccess) this).auram$theurgyBlockEntity());
        return TheurgyAdaptations.reduce(stock, TheurgyAdaptations.benefit(owner, TheurgyAdaptations.Perk.FLUX));
    }
}
