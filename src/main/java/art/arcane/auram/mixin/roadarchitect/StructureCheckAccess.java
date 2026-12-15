package art.arcane.auram.mixin.roadarchitect;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(StructureCheck.class)
public interface StructureCheckAccess {
    @Accessor("loadedChunks") Long2ObjectMap<Object2IntMap<Structure>> auram$knownStarts();
    @Invoker("tryLoadFromStorage") StructureCheckResult auram$readStarts(ChunkPos pos, Structure structure,
                                                                         boolean skipKnown, long key);
}
