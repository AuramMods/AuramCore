package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.compat.jei.category.SpoutCategory;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

@Pseudo
@Mixin(value = SpoutCategory.class, remap = false)
abstract class DeferredCreateSpoutRecipesMixin {
    @Unique private static final ThreadLocal<ItemStack> AURAM_CURRENT_SPOUT_ITEM = new ThreadLocal<>();
    @Unique private static final ThreadLocal<Collection<FluidStack>> AURAM_SPOUT_FLUIDS = new ThreadLocal<>();

    @WrapMethod(method = "consumeRecipes")
    private static void auram$fillOneItemAtATime(Consumer<FillingRecipe> recipes, IIngredientManager ingredients,
                                               Operation<Void> original) {
        if (!JeiStartWork.isBatchingRecipeRegistration()) {
            original.call(recipes, ingredients);
            return;
        }
        var items = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK);
        var fluids = ingredients.getAllIngredients(ForgeTypes.FLUID_STACK);
        JeiStartWork.forEach(items.iterator(), item -> {
            AURAM_CURRENT_SPOUT_ITEM.set(item);
            AURAM_SPOUT_FLUIDS.set(fluids);
            try {
                original.call(recipes, ingredients);
            } finally {
                AURAM_CURRENT_SPOUT_ITEM.remove();
                AURAM_SPOUT_FLUIDS.remove();
            }
        });
    }

    @WrapOperation(method = "consumeRecipes", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lmezz/jei/api/runtime/IIngredientManager;getAllIngredients(Lmezz/jei/api/ingredients/IIngredientType;)"
                    + "Ljava/util/Collection;"))
    private static Collection<FluidStack> auram$reuseFluids(IIngredientManager ingredients,
            IIngredientType<FluidStack> type, Operation<Collection<FluidStack>> original) {
        var fluids = AURAM_SPOUT_FLUIDS.get();
        return fluids == null ? original.call(ingredients, type) : fluids;
    }

    @WrapOperation(method = "consumeRecipes", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lmezz/jei/api/runtime/IIngredientManager;getAllIngredients(Lmezz/jei/api/ingredients/IIngredientType;)"
                    + "Ljava/util/Collection;"))
    private static Collection<ItemStack> auram$onlyTheCurrentItem(IIngredientManager ingredients,
            IIngredientType<ItemStack> type, Operation<Collection<ItemStack>> original) {
        ItemStack current = AURAM_CURRENT_SPOUT_ITEM.get();
        return current == null ? original.call(ingredients, type) : List.of(current);
    }
}
