package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityFieldCreator;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityFieldCreator.class)
abstract class AuraFieldMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean auram$fieldBrokeBlock(Level world, BlockPos pos, boolean drops, Operation<Boolean> original) {
        boolean destroyed = original.call(world, pos, drops);
        if (destroyed) NaturistProgress.work(NaturistProgress.owner((BlockEntityFieldCreator) (Object) this),
                "devices/field", 15, "field", 1, 15);
        return destroyed;
    }
}
