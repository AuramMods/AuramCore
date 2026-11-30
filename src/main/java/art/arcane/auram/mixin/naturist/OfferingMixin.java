package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityOfferingTable;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Queue;

@Mixin(value = BlockEntityOfferingTable.class, remap = false)
abstract class OfferingMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
            target = "Ljava/util/Queue;add(Ljava/lang/Object;)Z"))
    private boolean auram$queued(Queue<ItemStack> result, Object output, Operation<Boolean> original) {
        boolean added = original.call(result, output);
        if (added && output instanceof ItemStack stack)
            NaturistProgress.offering((BlockEntityOfferingTable) (Object) this, stack);
        return added;
    }
}
