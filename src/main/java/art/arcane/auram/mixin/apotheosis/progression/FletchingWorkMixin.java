package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.shadowsoffire.apotheosis.Apoth;
import net.minecraft.core.NonNullList;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "dev.shadowsoffire.apotheosis.village.fletching.FletchingContainer$FletchingResultSlot", remap = false)
abstract class FletchingWorkMixin {
    @WrapOperation(method = "onTake", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/crafting/RecipeManager;getRemainingItemsFor(Lnet/minecraft/world/item/crafting/RecipeType;Lnet/minecraft/world/Container;Lnet/minecraft/world/level/Level;)Lnet/minecraft/core/NonNullList;"))
    private <C extends Container> NonNullList<ItemStack> auram$fletchingResult(RecipeManager recipes, RecipeType<? extends Recipe<C>> type,
                                                                                C matrix, Level level, Operation<NonNullList<ItemStack>> original,
                                                                                @Share("fletchingOutput") LocalRef<ItemStack> output) {
        if (!level.isClientSide && matrix instanceof CraftingContainer crafting) {
            output.set(recipes.getRecipeFor(Apoth.RecipeTypes.FLETCHING, crafting, level)
                    .map(recipe -> recipe.assemble(crafting, level.registryAccess())).orElse(ItemStack.EMPTY));
        }
        return original.call(recipes, type, matrix, level);
    }

    @Inject(method = "onTake", remap = true, at = @At("RETURN"))
    private void auram$paidFletching(Player player, ItemStack stack, CallbackInfo ci, @Share("fletchingOutput") LocalRef<ItemStack> output) {
        ItemStack result = output.get();
        if (result == null || result.isEmpty()) return;
        ApotheologyProgress.fletched(player, result);
        ApotheologyAdaptations.extraArrows(player, result);
    }
}
