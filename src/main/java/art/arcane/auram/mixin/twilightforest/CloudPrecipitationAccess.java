package art.arcane.auram.mixin.twilightforest;

import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "twilightforest.client.CloudEvents$PrecipitationRenderHelper", remap = false)
public interface CloudPrecipitationAccess {
    @Accessor("precipitation")
    Biome.Precipitation auram$precipitation();
}
