package art.arcane.auram.mixin.adapt;

import net.minecraft.world.food.FoodData;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AdaptFoodSaturationTest {
    @Test
    public void creditsTheWholeMealAtAndNearFullHunger() {
        for (int hunger : new int[]{19, 20}) {
            FoodData food = new FoodData();
            food.setFoodLevel(hunger);
            food.setSaturation(2F);

            int nutrition = AdaptFoodSaturationMixin.auram$restoreNutrition(hunger, 8, 20 - hunger);
            food.eat(nutrition, 0.8F);

            assertEquals(20, food.getFoodLevel());
            assertEquals(14.8F, food.getSaturationLevel(), 0.001F);
        }
    }

    @Test
    public void stillCapsSaturationAtTheFoodLevel() {
        FoodData food = new FoodData();
        food.setFoodLevel(20);
        food.setSaturation(18F);
        food.eat(AdaptFoodSaturationMixin.auram$restoreNutrition(20, 8, 0), 0.8F);

        assertEquals(20F, food.getSaturationLevel(), 0.001F);
    }

    @Test
    public void preservesNormalNutritionAndExplicitEventChanges() {
        assertEquals(8, AdaptFoodSaturationMixin.auram$restoreNutrition(10, 8, 8));
        assertEquals(2, AdaptFoodSaturationMixin.auram$restoreNutrition(17, 8, 2));
        assertEquals(0, AdaptFoodSaturationMixin.auram$restoreNutrition(19, 8, 0));
        assertEquals(Integer.MIN_VALUE, AdaptFoodSaturationMixin.auram$restoreNutrition(20, 8, Integer.MIN_VALUE));
    }
}
