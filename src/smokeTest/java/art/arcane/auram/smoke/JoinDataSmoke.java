package art.arcane.auram.smoke;

import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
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
        if (manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(wood)).get().findAny().isEmpty()
                || manager.createRecipeLookup(RecipeTypes.CRAFTING).limitFocus(List.of(ladder)).get().findAny().isEmpty()) {
            throw new IllegalStateException("JEI crafting lookup or usage returned no recipes");
        }
        var category = manager.createRecipeCategoryLookup().limitTypes(List.of(RecipeTypes.CRAFTING)).get().findFirst().orElseThrow();
        var player = Minecraft.getInstance().player;
        if (player == null || runtime.getRecipeTransferManager()
                .getRecipeTransferHandler(new CraftingMenu(0, player.getInventory()), category).isEmpty()) {
            throw new IllegalStateException("JEI crafting transfer handler was unavailable");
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
