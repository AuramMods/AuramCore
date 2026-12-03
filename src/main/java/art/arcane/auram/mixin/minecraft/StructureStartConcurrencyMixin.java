package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.StructureLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureStart.class)
public abstract class StructureStartConcurrencyMixin {
    @Unique private final Object auram$referenceCountLock = new Object();

    @WrapMethod(method = "placeInChunk")
    private void auram$placeSharedGenerator(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
            RandomSource random, BoundingBox bounds, ChunkPos pos, Operation<Void> original) {
        StructureLocks.withGenerationLock(((StructureStart) (Object) this).getStructure(), () ->
                original.call(level, manager, generator, random, bounds, pos));
    }

    @WrapMethod(method = "addReference")
    private void auram$incrementReferenceCount(Operation<Void> original) {
        synchronized (auram$referenceCountLock) {
            original.call();
        }
    }

    @WrapOperation(method = {"getReferences", "canBeReferenced", "createTag"}, at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/level/levelgen/structure/StructureStart;references:I", opcode = Opcodes.GETFIELD))
    private int auram$readReferenceCount(StructureStart start, Operation<Integer> original) {
        synchronized (auram$referenceCountLock) {
            return original.call(start);
        }
    }
}
