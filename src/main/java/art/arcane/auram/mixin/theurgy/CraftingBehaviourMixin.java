package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyAdaptations;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.incubator.IncubatorCraftingBehaviour;
import com.klikli_dev.theurgy.content.behaviour.CraftingBehaviour;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CraftingBehaviour.class, remap = false)
abstract class CraftingBehaviourMixin {
    @Shadow protected BlockEntity blockEntity;

    @ModifyExpressionValue(method = "tryFinishProcessing", at = @At(value = "INVOKE",
            target = "Lcom/klikli_dev/theurgy/content/behaviour/CraftingBehaviour;craft(Lnet/minecraft/world/item/crafting/Recipe;)Z"))
    private boolean auram$recordPaidBatch(boolean success, Recipe<?> recipe) {
        if (success) TheurgyProgress.completed(blockEntity, recipe.getId());
        return success;
    }

    @ModifyExpressionValue(method = "tryFinishProcessing", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lcom/klikli_dev/theurgy/content/behaviour/CraftingBehaviour;totalTime:I"))
    private int auram$recombinationThreshold(int stock) {
        if (!((Object) this instanceof IncubatorCraftingBehaviour)) return stock;
        var owner = TheurgyProgress.operator(blockEntity);
        return TheurgyAdaptations.reduce(stock, TheurgyAdaptations.benefit(owner, TheurgyAdaptations.Perk.RECOMBINATION));
    }
}
