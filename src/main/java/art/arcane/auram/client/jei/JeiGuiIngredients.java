package art.arcane.auram.client.jei;

import mezz.jei.api.helpers.IModIdHelper;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.gui.ingredients.IListElementInfo;
import mezz.jei.gui.ingredients.ListElementInfo;

import java.util.ArrayList;
import java.util.List;

public final class JeiGuiIngredients {
    private static List<IListElementInfo<?>> prepared;

    private JeiGuiIngredients() {}

    public static List<IListElementInfo<?>> prepare(IIngredientManager manager, IModIdHelper modIds) {
        var output = new ArrayList<IListElementInfo<?>>();
        for (var type : manager.getRegisteredIngredientTypes()) collect(manager, modIds, type, output);
        return output;
    }

    private static <T> void collect(IIngredientManager manager, IModIdHelper modIds, IIngredientType<T> type,
                                    List<IListElementInfo<?>> output) {
        JeiStartWork.forEach(manager.getAllIngredients(type).iterator(), ingredient -> {
            var typed = manager.createTypedIngredient(type, ingredient);
            if (typed.isEmpty()) return;
            var element = ListElementInfo.create(typed.get(), manager, modIds);
            if (element != null) output.add(element);
        });
    }

    public static List<IListElementInfo<?>> prepared() {
        return prepared;
    }

    public static void withPrepared(List<IListElementInfo<?>> list, Runnable register) {
        prepared = list;
        try {
            register.run();
        } finally {
            prepared = null;
        }
    }
}
