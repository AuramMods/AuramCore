package art.arcane.auram.mixin.adapt;

import net.minecraft.world.food.FoodData;
import org.junit.Test;

import java.lang.reflect.Modifier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AdaptFoodSaturationTest {
    @Test
    public void creditsTheWholeMealAtAndNearFullHunger() {
        for (int hunger : new int[]{19, 20}) {
            FoodData food = new FoodData();
            food.setFoodLevel(hunger);
            food.setSaturation(2F);

            int nutrition = restoreNutrition(hunger, 8, 20 - hunger);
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
        food.eat(restoreNutrition(20, 8, 0), 0.8F);

        assertEquals(20F, food.getSaturationLevel(), 0.001F);
    }

    @Test
    public void preservesNormalNutritionAndExplicitEventChanges() {
        assertEquals(8, restoreNutrition(10, 8, 8));
        assertEquals(2, restoreNutrition(17, 8, 2));
        assertEquals(0, restoreNutrition(19, 8, 0));
        assertEquals(Integer.MIN_VALUE, restoreNutrition(20, 8, Integer.MIN_VALUE));
    }

    private static int restoreNutrition(int hunger, int nutrition, int adjusted) {
        try {
            var method = AdaptFoodSaturationMixin.class.getDeclaredMethod("auram$restoreNutrition", int.class, int.class, int.class);
            assertTrue("Mixin helpers must be private", Modifier.isPrivate(method.getModifiers()));
            method.setAccessible(true);
            return (int) method.invoke(null, hunger, nutrition, adjusted);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError(exception);
        }
    }
}
