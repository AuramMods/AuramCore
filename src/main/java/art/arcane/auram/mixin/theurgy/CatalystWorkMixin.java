package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.mercurycatalyst.MercuryCatalystCraftingBehaviour;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MercuryCatalystCraftingBehaviour.class, remap = false)
abstract class CatalystWorkMixin {
    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lcom/klikli_dev/theurgy/content/capability/MercuryFluxStorage;receiveEnergy(IZ)I"))
    private int auram$recordConvertedFlux(int accepted) {
        if (accepted > 0) TheurgyProgress.converted(((CraftingBehaviourAccess) this).auram$theurgyBlockEntity());
        return accepted;
    }
}
