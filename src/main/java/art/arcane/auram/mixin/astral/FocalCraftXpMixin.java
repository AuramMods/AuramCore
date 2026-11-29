package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralGameplayXp;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import hellfirepvp.astralsorcery.common.recipe.focal.drop.ActiveFocalCombineRecipe;
import hellfirepvp.astralsorcery.common.recipe.focal.drop.FocalCombineCraftingInput;
import hellfirepvp.astralsorcery.common.recipe.focal.drop.FocalCombineRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ActiveFocalCombineRecipe.class, remap = false)
abstract class FocalCraftXpMixin {
    @WrapOperation(method = "finish", at = @At(value = "INVOKE",
            target = "Lhellfirepvp/astralsorcery/common/recipe/focal/drop/FocalCombineRecipe;createOutput(Lhellfirepvp/astralsorcery/common/recipe/focal/drop/FocalCombineCraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)V"))
    private void auram$awardOwnedFocalCraft(FocalCombineRecipe recipe, FocalCombineCraftingInput input,
                                            HolderLookup.Provider registry, Operation<Void> original) {
        var items = input.getInputs();
        ServerPlayer actor = items.isEmpty() || !(items.get(0).getOwner() instanceof ServerPlayer player) ? null : player;
        boolean personallySupplied = actor != null && items.stream().allMatch(item -> item.getOwner() == actor);
        original.call(recipe, input, registry);
        if (personallySupplied) AstralGameplayXp.focalCraft(actor);
    }
}
