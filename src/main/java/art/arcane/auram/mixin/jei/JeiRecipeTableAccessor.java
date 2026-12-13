package art.arcane.auram.mixin.jei;

import mezz.jei.api.recipe.RecipeType;
import mezz.jei.library.recipes.collect.IngredientToRecipesMap;
import mezz.jei.library.recipes.collect.RecipeIngredientTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Pseudo
@Mixin(value = RecipeIngredientTable.class, remap = false)
public interface JeiRecipeTableAccessor {
    @Accessor("map") Map<RecipeType<?>, IngredientToRecipesMap<?>> auram$types();
}
