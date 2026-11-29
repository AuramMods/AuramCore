package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumAdaptations;
import art.arcane.auram.compat.malum.MalumWorkstation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.sammy.malum.common.block.curiosities.spirit_crucible.SpiritCrucibleCoreBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpiritCrucibleCoreBlockEntity.class, remap = false)
public class FocusingSpeedMixin {
    @ModifyExpressionValue(method = {"tick", "craft"}, at = @At(value = "FIELD",
            target = "Lcom/sammy/malum/common/recipe/SpiritFocusingRecipe;time:I"))
    private int auram$focusingTime(int ticks) {
        var machine = (SpiritCrucibleCoreBlockEntity) (Object) this;
        var supplier = ((MalumWorkstation) machine).auram$workInput().owner(machine.getLevel(), machine.inventory.getStackInSlot(0));
        return MalumAdaptations.focusingTime(supplier, ticks);
    }
}
