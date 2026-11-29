package art.arcane.auram.mixin.bloodmagic;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import wayoftime.bloodmagic.core.data.BMWorldSavedData;
import wayoftime.bloodmagic.core.data.SoulNetwork;

import java.util.Map;
import java.util.UUID;

@Mixin(value = BMWorldSavedData.class, remap = false)
public interface SoulNetworksAccess {
    @Accessor("soulNetworks")
    Map<UUID, SoulNetwork> auram$existingNetworks();
}
