package art.arcane.auram.mixin.iceandfire;

import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldGenRegion.class)
public interface HiveRegionAccess {
    @Accessor("writeRadiusCutoff")
    int auram$hiveWriteRadius();
}
