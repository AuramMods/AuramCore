package art.arcane.auram.mixin.industrialforegoing;

import art.arcane.auram.client.jei.JeiStartWork;
import art.arcane.auram.compat.industrialforegoing.StoneWorkRecipeBuild;
import art.arcane.auram.compat.industrialforegoing.StoneWorkRecipeLookup;
import com.buuz135.industrial.block.resourceproduction.tile.MaterialStoneWorkFactoryTile;
import com.buuz135.industrial.plugin.jei.category.StoneWorkCategory;
import com.buuz135.industrial.recipe.StoneWorkGenerateRecipe;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Iterator;
import java.util.List;

@Pseudo
@Mixin(targets = "com.buuz135.industrial.plugin.jei.JEICustomPlugin", remap = false)
abstract class StoneWorkRecipeRegistrationMixin {
    @Unique private static final boolean AURAM_VERIFY_STONEWORK = Boolean.getBoolean("auram.join.verifyStoneWork");

    @Shadow
    public abstract ItemStack getStoneWorkOutputFrom(ItemStack stack, List<MaterialStoneWorkFactoryTile.StoneWorkAction> modes);

    @Shadow
    public abstract List<StoneWorkCategory.Wrapper> findAllStoneWorkOutputs(ItemStack stack, List<MaterialStoneWorkFactoryTile.StoneWorkAction> modes);

    @WrapOperation(method = "registerRecipes", at = @At(value = "INVOKE", target = "Ljava/util/List;iterator()Ljava/util/Iterator;"))
    private Iterator<StoneWorkGenerateRecipe> auram$buildStoneWorkAcrossFrames(
            List<StoneWorkGenerateRecipe> generators, Operation<Iterator<StoneWorkGenerateRecipe>> iterator,
            @Share("stoneWorkGenerators") LocalRef<Iterator<StoneWorkGenerateRecipe>> pending) {
        var source = iterator.call(generators);
        if (!JeiStartWork.isBatchingRecipeRegistration()) return source;
        pending.set(source);
        return Collections.emptyIterator();
    }

    @WrapOperation(method = "registerRecipes", slice = @Slice(from = @At(value = "FIELD", target =
            "Lcom/buuz135/industrial/plugin/jei/IndustrialRecipeTypes;STONE_WORK:Lmezz/jei/api/recipe/RecipeType;")),
            at = @At(value = "INVOKE", ordinal = 0, target =
                    "Lmezz/jei/api/registration/IRecipeRegistration;addRecipes(Lmezz/jei/api/recipe/RecipeType;Ljava/util/List;)V"))
    private void auram$submitAfterBuildingStoneWork(IRecipeRegistration registration, RecipeType<StoneWorkCategory.Wrapper> type,
            List<StoneWorkCategory.Wrapper> recipes, Operation<Void> submit,
            @Share("stoneWorkGenerators") LocalRef<Iterator<StoneWorkGenerateRecipe>> pending) {
        var generators = pending.get();
        if (generators == null) {
            submit.call(registration, type, recipes);
            return;
        }
        var auditInputs = new ArrayList<StoneWorkGenerateRecipe>();
        if (AURAM_VERIFY_STONEWORK) generators.forEachRemaining(auditInputs::add);
        var build = new StoneWorkRecipeBuild(List.of(MaterialStoneWorkFactoryTile.ACTION_RECIPES),
                AURAM_VERIFY_STONEWORK ? auditInputs.iterator() : generators, recipes, this::getStoneWorkOutputFrom);
        JeiStartWork.repeat(build::step);
        JeiStartWork.enqueueBatchedRecipeRegistration(() -> {
            if (AURAM_VERIFY_STONEWORK) auram$verifyStoneWork(auditInputs, recipes);
            submit.call(registration, type, recipes);
        });
    }

    @Unique
    private void auram$verifyStoneWork(List<StoneWorkGenerateRecipe> generators, List<StoneWorkCategory.Wrapper> actual) {
        // Compare against the stock recursive walk on the same RecipeManager and registry state.
        var expected = new ArrayList<StoneWorkCategory.Wrapper>();
        var seen = new HashSet<net.minecraft.world.item.Item>();
        StoneWorkRecipeLookup.duringRegistration(() -> {
            for (var generator : generators) {
                var matches = findAllStoneWorkOutputs(generator.output, new ArrayList<>());
                var shortest = new LinkedHashMap<net.minecraft.world.item.Item, Long>();
                for (var match : matches) {
                    long steps = auram$steps(match);
                    shortest.merge(match.getOutput().getItem(), steps, Math::min);
                }
                for (var match : matches) {
                    var item = match.getOutput().getItem();
                    if (auram$steps(match) == shortest.get(item) && seen.add(item)) expected.add(match);
                }
            }
        });
        if (actual.size() != expected.size()) {
            throw new IllegalStateException("StoneWork lookup count differs: " + actual.size() + " vs " + expected.size());
        }
        for (int index = 0; index < expected.size(); index++) {
            var stock = expected.get(index);
            var staged = actual.get(index);
            if (!ItemStack.matches(stock.getInput(), staged.getInput()) || !ItemStack.matches(stock.getOutput(), staged.getOutput())
                    || !stock.getModes().equals(staged.getModes())) {
                throw new IllegalStateException("StoneWork lookup differs from the stock recipe at index " + index);
            }
        }
        com.mojang.logging.LogUtils.getLogger().info("Verified {} staged StoneWork recipes against the stock walk", actual.size());
    }

    @Unique
    private static long auram$steps(StoneWorkCategory.Wrapper wrapper) {
        return wrapper.getModes().stream().filter(mode -> !mode.getAction().equalsIgnoreCase("none")).count();
    }

    @WrapMethod(method = "registerRecipes")
    private void auram$shareStoneWorkMisses(IRecipeRegistration registration, Operation<Void> original) {
        StoneWorkRecipeLookup.duringRegistration(() -> original.call(registration));
    }
}
