package art.arcane.auram.mixin.astral;

import art.arcane.auram.compat.astral.AstralGameplayXp;
import hellfirepvp.astralsorcery.common.recipe.RecipeHolder;
import hellfirepvp.astralsorcery.common.recipe.liquid.ActiveLiquidStarlightRecipe;
import hellfirepvp.astralsorcery.common.recipe.liquid.LiquidStarlightRecipe;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ActiveLiquidStarlightRecipe.class, remap = false)
abstract class LiquidCraftXpMixin {
    @Inject(method = "doServerCraftTick", at = @At(value = "NEW",
            target = "hellfirepvp/astralsorcery/common/event/RecipeEvent$LiquidStarlight$End"))
    private static void auram$awardLiquidStarlight(ItemEntity input, Level level, RandomSource random,
                                                   RecipeHolder<LiquidStarlightRecipe> recipe, int tick, CallbackInfo ci) {
        if (input.getOwner() instanceof ServerPlayer player) AstralGameplayXp.liquidCraft(player);
    }
}
