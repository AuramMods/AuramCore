package art.arcane.auram.smoke;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = "auram_patch_smoke", value = Dist.CLIENT)
public final class JoinDataSmoke {
    private static final boolean ENABLED = Boolean.getBoolean("auram.smoke.verifyJoinData");
    private static final ResourceLocation ID = ResourceLocation.parse("auram_join_smoke:fixture");
    private static final TagKey<net.minecraft.world.item.Item> TAG = TagKey.create(Registries.ITEM, ID);
    private static boolean sawReloadedRecipe;
    private static boolean sawReloadedTag;

    private JoinDataSmoke() {}

    @SubscribeEvent
    public static void recipes(RecipesUpdatedEvent event) {
        if (!ENABLED) return;
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        var fixture = event.getRecipeManager().byKey(ID);
        if (fixture.isPresent()) {
            var result = fixture.get().getResultItem(client.level.registryAccess());
            if (!result.is(Items.CLAY_BALL)) throw new IllegalStateException("Wrong join fixture recipe " + result);
        }
        sawReloadedRecipe = fixture.isPresent();
        WorldLoadCapture.mark("join_recipe_fixture_" + sawReloadedRecipe + "_count_" + event.getRecipeManager().getRecipes().size());
    }

    @SubscribeEvent
    public static void tags(TagsUpdatedEvent event) {
        if (!ENABLED || event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) return;
        boolean present = new ItemStack(Items.CLAY_BALL).is(TAG);
        sawReloadedTag = present;
        WorldLoadCapture.mark("join_tag_fixture_" + present);
    }

    @SubscribeEvent
    public static void movement(MovementInputUpdateEvent event) {
        if (ENABLED) WorldLoadClientCapture.sampleFirstMovement(event);
    }

    static boolean hasReloadedFixture() {
        return sawReloadedRecipe && sawReloadedTag;
    }

    static void verifyJei(IJeiRuntime runtime) {
        if (!ENABLED) return;
        var focus = runtime.getJeiHelpers().getFocusFactory();
        var manager = runtime.getRecipeManager();
        var wood = focus.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.OAK_PLANKS));
        var ladder = focus.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.LADDER));
        if (manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(wood)).get().findAny().isEmpty()) {
            throw new IllegalStateException("JEI crafting usage returned no recipes for oak planks");
        }
        var ladderRecipe = manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(ladder)).get()
                .filter(recipe -> !recipe.isSpecial() && !recipe.getIngredients().isEmpty())
                .filter(recipe -> recipe.getIngredients().stream().allMatch(input -> input.isEmpty() || input.getItems().length > 0))
                .findFirst().orElseThrow(() -> new IllegalStateException("No JEI ladder recipe with transferable ingredients"));
        var ironPickaxe = focus.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.IRON_PICKAXE));
        long anvilRecipes = manager.createRecipeLookup(RecipeTypes.ANVIL).limitFocus(List.of(ironPickaxe)).get().count();
        if (anvilRecipes == 0) throw new IllegalStateException("JEI anvil usage returned no recipes for an iron pickaxe");
        WorldLoadCapture.mark("jei_anvil_usage_count_" + anvilRecipes);
        var category = manager.getRecipeCategory(RecipeTypes.CRAFTING);
        var player = Minecraft.getInstance().player;
        if (player == null) throw new IllegalStateException("No local player for JEI recipe transfer");
        var inventory = new Inventory(player);
        int slot = 0;
        for (var input : ladderRecipe.getIngredients()) {
            if (input.isEmpty()) continue;
            ItemStack stack = input.getItems()[0].copy();
            stack.setCount(stack.getMaxStackSize());
            inventory.setItem(slot++, stack);
        }
        var menu = new CraftingMenu(0, inventory);
        var transfer = runtime.getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElseThrow();
        var layout = manager.createRecipeLayoutDrawable(category, ladderRecipe, focus.getEmptyFocusGroup()).orElseThrow();
        var transferError = transfer.transferRecipe(menu, ladderRecipe, layout.getRecipeSlotsView(), player, false, false);
        if (transferError != null) throw new IllegalStateException("JEI ladder transfer simulation failed: " + transferError);

        if (sawReloadedRecipe) {
            var clay = focus.createFocus(RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.CLAY_BALL));
            var stick = focus.createFocus(RecipeIngredientRole.INPUT, VanillaTypes.ITEM_STACK, new ItemStack(Items.STICK));
            for (var lookup : List.of(clay, stick)) {
                if (manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(lookup)).get()
                        .noneMatch(recipe -> recipe.getId().equals(ID))) {
                    throw new IllegalStateException("JEI index missed the reloaded recipe for " + lookup.getRole());
                }
            }
            WorldLoadCapture.mark("jei_reloaded_recipe_lookup_and_usage_verified");
        }
        var filter = runtime.getIngredientFilter();
        String previous = filter.getFilterText();
        try {
            filter.setFilterText("#attack");
            int matches = filter.getFilteredItemStacks().size();
            if (matches == 0) throw new IllegalStateException("JEI tooltip search returned no attack tooltips");
            WorldLoadCapture.mark("jei_tooltip_search_matches_" + matches);
        } finally {
            filter.setFilterText(previous);
        }
        WorldLoadCapture.mark("jei_recipe_usage_and_transfer_verified");
    }
}
