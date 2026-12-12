package art.arcane.auram.mixin.psi;

import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import vazkii.psi.api.PsiAPI;
import vazkii.psi.api.spell.detonator.IDetonationHandler;

@Pseudo
@Mixin(targets = "vazkii.psi.common.core.capability.CapabilityTriggerSensor", remap = false)
abstract class TriggerSensorMixin {
    /**
     * @author Auram
     * @reason Create Psi's per-query wrapper only when the requested capability matches.
     */
    @Overwrite
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        var detonation = PsiAPI.DETONATION_HANDLER_CAPABILITY;
        if (cap != detonation) return LazyOptional.empty();
        return detonation.orEmpty(cap, LazyOptional.of(() -> (IDetonationHandler) (Object) this));
    }
}
