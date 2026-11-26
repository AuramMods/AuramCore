package art.arcane.auram.smoke;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class JeiSearchParity {
    private JeiSearchParity() {}

    static void capture(IJeiRuntime runtime, int join) throws IOException, ReflectiveOperationException {
        var entries = new ArrayList<String>();
        var filter = runtime.getIngredientFilter();
        for (String term : List.of("", "furnace", "#durability", "#attack damage", "@minecraft furnace", "$logs", "stone -brick")) {
            filter.setFilterText(term);
            var stacks = filter.getFilteredItemStacks();
            entries.add("search " + term + "\t" + stacks.size());
            stacks.forEach(stack -> entries.add(stackKey(stack)));
        }

        var focusFactory = runtime.getJeiHelpers().getFocusFactory();
        var manager = runtime.getRecipeManager();
        var produce = focusFactory.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.OAK_PLANKS));
        var use = focusFactory.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.OAK_LOG));
        var planks = manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(produce)).get().toList();
        entries.add("crafting recipes " + planks.stream().map(Recipe::getId).sorted().toList());
        entries.add("crafting uses " + manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(use))
                .get().map(Recipe::getId).sorted().toList());
        var recipe = planks.stream().filter(r -> r.canCraftInDimensions(2, 2)).findFirst().orElseThrow();
        var category = manager.getRecipeCategory(RecipeTypes.CRAFTING);
        var layout = manager.createRecipeLayoutDrawable(category, recipe, focusFactory.getEmptyFocusGroup()).orElseThrow();
        var player = Minecraft.getInstance().player;
        var menu = new CraftingMenu(0, player.getInventory());
        var handler = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category);
        if (handler.isPresent()) {
            var error = handler.get().transferRecipe(menu, recipe, layout.getRecipeSlotsView(), player, false, false);
            entries.add("crafting transfer dry run " + (error == null ? "ready" : error.getType() + " " + error.getMissingCountHint()));
        } else {
            entries.add("crafting transfer unavailable");
        }
        Files.write(Path.of("world-load-jei-" + join + ".txt"), entries);

        var blockCutting = manager.getRecipeType(ResourceLocation.parse("create:block_cutting"));
        if (blockCutting.isEmpty()) return;
        var recipes = manager.createRecipeLookup(blockCutting.get()).get().toList();
        var cutting = new ArrayList<String>();
        for (Object entry : recipes) {
            var cuttingRecipe = (Recipe<?>) entry;
            cutting.add("group " + cuttingRecipe.getIngredients().get(0).getItems().length);
            for (var input : cuttingRecipe.getIngredients().get(0).getItems()) cutting.add("input " + stackKey(input));
            for (Object output : (List<?>) entry.getClass().getMethod("getOutputs").invoke(entry)) {
                cutting.add("output " + stackKey((ItemStack) output));
            }
        }
        Files.write(Path.of("world-load-create-block-cutting-" + join + ".txt"), cutting);
    }

    private static String stackKey(ItemStack stack) {
        return stack.save(new CompoundTag()).toString();
    }
}
