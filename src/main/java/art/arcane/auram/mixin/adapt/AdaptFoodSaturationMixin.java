package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.mod.event.PlayerHooks;
import art.arcane.auram.compat.adapt.AdaptFoodSaturation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = PlayerHooks.class, remap = false)
abstract class AdaptFoodSaturationMixin {
    @WrapMethod(method = "feeding")
    private static int auram$preserveSaturation(Player player, FoodData food, int nutrition,
                                                Operation<Integer> original) {
        int hunger = food.getFoodLevel();
        int adjusted = original.call(player, food, nutrition);
        return AdaptFoodSaturation.restoreNutrition(hunger, nutrition, adjusted);
    }
}
