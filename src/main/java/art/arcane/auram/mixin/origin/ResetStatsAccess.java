package art.arcane.auram.mixin.origin;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatsCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StatsCounter.class)
public interface ResetStatsAccess {
    @Accessor("stats")
    Object2IntMap<Stat<?>> auram$statValues();
}
