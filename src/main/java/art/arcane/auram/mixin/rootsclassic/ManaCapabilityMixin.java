package art.arcane.auram.mixin.rootsclassic;

import elucent.rootsclassic.capability.IManaCapability;
import elucent.rootsclassic.capability.RootsCapabilityManager;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "elucent.rootsclassic.capability.ManaCapability", remap = false)
abstract class ManaCapabilityMixin {
    /**
     * @author Auram
     * @reason Allocate a fresh mana wrapper only for requests this provider handles.
     */
    @Overwrite
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        var mana = RootsCapabilityManager.MANA_CAPABILITY;
        if (cap != mana) return LazyOptional.empty();
        return mana.orEmpty(cap, LazyOptional.of(() -> (IManaCapability) (Object) this));
    }
}
