package art.arcane.auram.mixin.jei;

import art.arcane.auram.client.jei.JeiStartWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mezz.jei.api.recipe.vanilla.IJeiAnvilRecipe;
import mezz.jei.library.plugins.vanilla.anvil.AnvilRecipeMaker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Pseudo
@Mixin(value = AnvilRecipeMaker.class, remap = false)
abstract class DeferredJeiAnvilRecipesMixin {
    @WrapOperation(method = "getAnvilRecipes", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;toList()Ljava/util/List;"))
    private static List<IJeiAnvilRecipe> auram$prepareAnvilRecipesAcrossFrames(Stream<IJeiAnvilRecipe> recipes,
                                                                             Operation<List<IJeiAnvilRecipe>> collect) {
        if (!JeiStartWork.isBatchingRecipeRegistration()) return collect.call(recipes);

        // Consume the stock repair and enchantment streams in their original order.
        var result = new ArrayList<IJeiAnvilRecipe>();
        JeiStartWork.forEach(recipes.iterator(), result::add);
        return result;
    }
}
