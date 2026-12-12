package art.arcane.auram.mixin.relics;

import it.hurts.sskirillss.relics.capability.entries.IRelicsCapability;
import it.hurts.sskirillss.relics.init.CapabilityRegistry;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "it.hurts.sskirillss.relics.capability.entries.IRelicsCapability$RelicsCapabilityProvider", remap = false)
abstract class CapabilityProviderMixin {
    @Shadow @Final private IRelicsCapability backend;

    /**
     * @author Auram
     * @reason Only allocate the lazy backend wrapper for Relics data requests.
     */
    @Overwrite
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        var data = CapabilityRegistry.DATA;
        if (cap != data) return LazyOptional.empty();
        return data.orEmpty(cap, LazyOptional.of(() -> backend));
    }
}
