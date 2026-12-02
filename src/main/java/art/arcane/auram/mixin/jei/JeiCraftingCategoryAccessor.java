package art.arcane.auram.mixin.jei;

import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import mezz.jei.library.plugins.vanilla.crafting.CraftingRecipeCategory;
import mezz.jei.library.recipes.ExtendableRecipeCategoryHelper;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(value = CraftingRecipeCategory.class, remap = false)
public interface JeiCraftingCategoryAccessor {
    @Accessor("extendableHelper")
    ExtendableRecipeCategoryHelper<Recipe<?>, ICraftingCategoryExtension> auram$extensions();
}
