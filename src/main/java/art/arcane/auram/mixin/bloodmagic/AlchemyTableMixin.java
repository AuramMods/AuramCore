package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicAdaptations;
import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.api.event.BloodMagicCraftedEvent;
import wayoftime.bloodmagic.common.tile.TileAlchemyTable;
import wayoftime.bloodmagic.recipe.RecipeAlchemyTable;
import wayoftime.bloodmagic.recipe.flask.RecipePotionFlaskBase;

@Mixin(value = TileAlchemyTable.class, remap = false)
abstract class AlchemyTableMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/recipe/RecipeAlchemyTable;getTicks()I"))
    private int auram$brewRecipeFaster(RecipeAlchemyTable recipe, Operation<Integer> original) {
        return BloodMagicAdaptations.brewingTicks((TileAlchemyTable) (Object) this, original.call(recipe));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/recipe/flask/RecipePotionFlaskBase;getTicks()I"))
    private int auram$brewFlaskFaster(RecipePotionFlaskBase recipe, Operation<Integer> original) {
        return BloodMagicAdaptations.brewingTicks((TileAlchemyTable) (Object) this, original.call(recipe));
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/common/tile/TileAlchemyTable;consumeInventory(Lwayoftime/bloodmagic/recipe/RecipeAlchemyTable;)V"))
    private void auram$awardAlchemy(TileAlchemyTable table, RecipeAlchemyTable recipe, Operation<Void> original,
                                   @Local BloodMagicCraftedEvent.AlchemyTable event) {
        original.call(table, recipe);
        BloodMagicProgress.alchemyCraft(table, event.getOutput(), false);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/common/tile/TileAlchemyTable;consumeInventory(Lwayoftime/bloodmagic/recipe/flask/RecipePotionFlaskBase;)V"))
    private void auram$awardFlask(TileAlchemyTable table, RecipePotionFlaskBase recipe, Operation<Void> original) {
        original.call(table, recipe);
        BloodMagicProgress.alchemyCraft(table, table.getItem(TileAlchemyTable.outputSlot), true);
    }
}
