package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.AquiferReposition;
import art.arcane.auram.util.DrySkyAquifer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Aquifer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Arrays;

/** The grid size depends only on the 16-block chunk span, so a moved aquifer keeps its arrays. */
@Mixin(targets = "net.minecraft.world.level.levelgen.Aquifer$NoiseBasedAquifer")
abstract class AquiferRepositionMixin implements AquiferReposition {
    @Shadow @Final @Mutable protected int minGridX;
    @Shadow @Final @Mutable protected int minGridZ;
    @Shadow @Final protected Aquifer.FluidStatus[] aquiferCache;
    @Shadow @Final protected long[] aquiferLocationCache;
    @Shadow protected boolean shouldScheduleFluidUpdate;

    @Override
    public void auram$reposition(ChunkPos chunk) {
        minGridX = Math.floorDiv(chunk.getMinBlockX(), 16) - 1;
        minGridZ = Math.floorDiv(chunk.getMinBlockZ(), 16) - 1;
        Arrays.fill(aquiferLocationCache, Long.MAX_VALUE);
        Arrays.fill(aquiferCache, null);
        shouldScheduleFluidUpdate = false;
        if ((Object) this instanceof DrySkyAquifer sky) sky.auram$resetSky(chunk);
    }
}
