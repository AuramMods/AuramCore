package art.arcane.auram.mixin.jei;

import com.google.common.collect.Multimap;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.library.recipes.collect.RecipeIngredientTable;
import mezz.jei.library.recipes.collect.RecipeMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(value = RecipeMap.class, remap = false)
public interface JeiRecipeMapAccessor {
    @Accessor("ingredientUidToCategoryMap") Multimap<Object, RecipeType<?>> auram$categories();
    @Accessor("recipeTable") RecipeIngredientTable auram$table();
}
