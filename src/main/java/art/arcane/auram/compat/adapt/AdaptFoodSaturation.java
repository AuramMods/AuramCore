package art.arcane.auram.compat.adapt;

public final class AdaptFoodSaturation {
    private AdaptFoodSaturation() {}

    public static int restoreNutrition(int hunger, int nutrition, int adjusted) {
        // FoodData caps hunger itself and uses the same nutrition input for the saturation gain.
        // Keep Adapt's event result if a listener changed the hunger target or canceled the meal.
        int room = 20 - hunger;
        return room >= 0 && adjusted == room && nutrition > room ? nutrition : adjusted;
    }
}
