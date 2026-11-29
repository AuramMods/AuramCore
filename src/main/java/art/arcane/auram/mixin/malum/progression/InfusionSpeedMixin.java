package art.arcane.auram.mixin.malum.progression;

import art.arcane.auram.compat.malum.MalumAdaptations;
import art.arcane.auram.compat.malum.MalumWorkstation;
import com.sammy.malum.common.block.curiosities.spirit_altar.SpiritAltarBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = SpiritAltarBlockEntity.class, remap = false)
public class InfusionSpeedMixin {
    @ModifyConstant(method = "tick", constant = @Constant(floatValue = 300F))
    private float auram$infusionTime(float ticks) {
        var machine = (SpiritAltarBlockEntity) (Object) this;
        var supplier = ((MalumWorkstation) machine).auram$workInput().owner(machine.getLevel(), machine.inventory.getStackInSlot(0));
        return MalumAdaptations.infusionTime(supplier, ticks);
    }
}
