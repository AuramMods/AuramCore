package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.recipe.ApplyModifierRecipe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SmithingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(SmithingMenu.class)
abstract class ArcaneSmithingMixin {
    @Shadow private SmithingRecipe selectedRecipe;

    @WrapMethod(method = "onTake")
    private void arcane$modifierTaken(Player player, ItemStack stack, Operation<Void> original) {
        var recipe = selectedRecipe;
        boolean hasResult = !stack.isEmpty();
        original.call(player, stack);
        if (hasResult && recipe instanceof ApplyModifierRecipe modifier) {
            ArcaneProgress.work(player, "modifier/" + modifier.getId(), 13, "modifiers", 1, 18);
        }
    }
}
