package art.arcane.auram.mixin.lithostitched;

import art.arcane.auram.util.JigsawFreeSpace;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.apache.commons.lang3.mutable.MutableObject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "dev.worldgen.lithostitched.worldgen.structure.AlternateJigsawGenerator$StructurePoolGenerator", remap = false)
public abstract class JigsawChildSpaceMixin {
    @Redirect(method = "generatePiece", at = @At(value = "NEW", target =
            "()Lorg/apache/commons/lang3/mutable/MutableObject;"), allow = 1)
    private MutableObject<?> auram$trackInteriorSpace() {
        return new JigsawFreeSpace(null);
    }

    @WrapOperation(method = {"generatePiece", "findValidChildPiece"}, at = @At(value = "INVOKE", target =
            "Lorg/apache/commons/lang3/mutable/MutableObject;getValue()Ljava/lang/Object;"), require = 3, allow = 3)
    private Object auram$useOriginalShape(MutableObject<?> holder, Operation<Object> original) {
        // generatePiece uses this to test initialization. The two candidate reads feed the operations below.
        return holder instanceof JigsawFreeSpace space ? space.base() : original.call(holder);
    }

    @WrapOperation(method = "findValidChildPiece", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/phys/shapes/Shapes;joinIsNotEmpty(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Z", remap = true))
    private boolean auram$testInsetBox(VoxelShape first, VoxelShape second, BooleanOp op,
                                      Operation<Boolean> original, @Local(argsOnly = true) MutableObject<VoxelShape> holder) {
        if (!(holder instanceof JigsawFreeSpace space)) return original.call(first, second, op);
        var candidate = op == BooleanOp.ONLY_SECOND ? JigsawFreeSpace.insetBounds(second) : null;
        if (candidate == null) {
            return original.call(space.getValue(), second, op);
        }
        // The probe is a single box inset by 1/4 block. Its boundaries are never within
        // the voxel epsilon of an integer removal. Check the unchanged initial shape exactly.
        return original.call(first, second, op) || space.intersectsReserved(candidate);
    }

    @WrapOperation(method = "findValidChildPiece", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/phys/shapes/Shapes;joinUnoptimized(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Lnet/minecraft/world/phys/shapes/VoxelShape;", remap = true))
    private VoxelShape auram$reserveAcceptedBox(VoxelShape first, VoxelShape second, BooleanOp op,
                                               Operation<VoxelShape> original, @Local(argsOnly = true) MutableObject<VoxelShape> holder) {
        if (!(holder instanceof JigsawFreeSpace space)) return original.call(first, second, op);
        if (op == BooleanOp.ONLY_FIRST && space.reserve(second)) return first;
        return original.call(space.getValue(), second, op);
    }

    @WrapOperation(method = "findValidChildPiece", at = @At(value = "INVOKE", target =
            "Lorg/apache/commons/lang3/mutable/MutableObject;setValue(Ljava/lang/Object;)V"))
    private void auram$keepDeferredRemovals(MutableObject<?> holder, Object value, Operation<Void> original) {
        if (!(holder instanceof JigsawFreeSpace space) || value != space.base()) original.call(holder, value);
    }
}
