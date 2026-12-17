package art.arcane.auram.mixin.minecraft;

import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PathNavigationRegion.class)
public interface ChronosRegionAccess {
    @Accessor("level") Level auram$world();
    @Accessor("chunks") ChunkAccess[][] auram$chunks();
    @Accessor("centerX") int auram$centerX();
    @Accessor("centerZ") int auram$centerZ();
}
