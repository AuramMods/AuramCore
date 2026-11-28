package art.arcane.auram.mixin.lithostitched;

import art.arcane.auram.util.JigsawFreeSpace;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.worldgen.lithostitched.worldgen.structure.AlternateJigsawGenerator", remap = false)
public abstract class JigsawRootSpaceMixin {
    @Redirect(method = "generate(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;ZIZ"
            + "Lnet/minecraft/world/level/chunk/ChunkGenerator;"
            + "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplateManager;"
            + "Lnet/minecraft/world/level/LevelHeightAccessor;Lnet/minecraft/util/RandomSource;"
            + "Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/levelgen/structure/PoolElementStructurePiece;"
            + "Ljava/util/List;Lnet/minecraft/world/phys/shapes/VoxelShape;)V", at = @At(value = "NEW", target =
            "(Ljava/lang/Object;)Lorg/apache/commons/lang3/mutable/MutableObject;"), allow = 1)
    private static MutableObject<?> auram$trackStartingSpace(Object initial) {
        return initial instanceof VoxelShape space ? new JigsawFreeSpace(space) : new MutableObject<>(initial);
    }
}
