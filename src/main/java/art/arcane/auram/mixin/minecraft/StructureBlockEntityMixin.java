package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.world.WorldgenBlockEntityChanges;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StructureTemplate.class)
abstract class StructureBlockEntityMixin {
    @WrapOperation(method = "placeInWorld", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;setChanged()V"))
    private void auram$markStructureBlockEntity(BlockEntity entity, Operation<Void> original,
                                                @Local(argsOnly = true) ServerLevelAccessor level) {
        if (level instanceof WorldGenRegion region) {
            WorldgenBlockEntityChanges.mark(region, entity.getBlockPos(), () -> original.call(entity));
        } else {
            original.call(entity);
        }
    }
}
