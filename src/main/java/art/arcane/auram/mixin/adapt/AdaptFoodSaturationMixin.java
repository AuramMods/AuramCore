package art.arcane.auram.mixin.adapt;

import art.arcane.adapt.mod.event.PlayerHooks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = PlayerHooks.class, remap = false)
abstract class AdaptFoodSaturationMixin {
    @WrapMethod(method = "feeding")
    private static int auram$preserveSaturation(Player player, FoodData food, int nutrition,
                                                Operation<Integer> original) {
        int hunger = food.getFoodLevel();
        int adjusted = original.call(player, food, nutrition);
        return auram$restoreNutrition(hunger, nutrition, adjusted);
    }

    @Unique
    private static int auram$restoreNutrition(int hunger, int nutrition, int adjusted) {
        // FoodData caps hunger itself and uses the same nutrition input for the saturation gain.
        // Keep Adapt's event result if a listener changed the hunger target or canceled the meal.
        int room = 20 - hunger;
        return room >= 0 && adjusted == room && nutrition > room ? nutrition : adjusted;
    }
}
