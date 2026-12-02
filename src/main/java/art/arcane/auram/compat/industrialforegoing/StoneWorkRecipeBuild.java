package art.arcane.auram.compat.industrialforegoing;

import com.buuz135.industrial.block.resourceproduction.tile.MaterialStoneWorkFactoryTile.StoneWorkAction;
import com.buuz135.industrial.plugin.jei.category.StoneWorkCategory.Wrapper;
import com.buuz135.industrial.recipe.StoneWorkGenerateRecipe;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BiFunction;

public final class StoneWorkRecipeBuild {
    private final List<StoneWorkAction> actions;
    private final Iterator<StoneWorkGenerateRecipe> generators;
    private final List<Wrapper> output;
    private final BiFunction<ItemStack, List<StoneWorkAction>, ItemStack> work;
    private final StoneWorkRecipeLookup.Registration crafting = new StoneWorkRecipeLookup.Registration();
    private final ArrayDeque<Iterator<StoneWorkAction>> levels = new ArrayDeque<>();
    private final ArrayList<StoneWorkAction> path = new ArrayList<>();
    private final HashSet<Item> registered = new HashSet<>();
    private final LinkedHashMap<Item, Wrapper> shortest = new LinkedHashMap<>();
    private ItemStack input;

    public StoneWorkRecipeBuild(List<StoneWorkAction> actions, Iterator<StoneWorkGenerateRecipe> generators,
                                List<Wrapper> output, BiFunction<ItemStack, List<StoneWorkAction>, ItemStack> work) {
        this.actions = actions.stream().filter(action -> !action.getAction().equals("none")).toList();
        this.generators = generators;
        this.output = output;
        this.work = work;
    }

    public boolean step() {
        if (levels.isEmpty()) {
            output.addAll(shortest.values());
            registered.addAll(shortest.keySet());
            shortest.clear();
            if (!generators.hasNext()) return true;
            input = generators.next().output;
            levels.push(actions.iterator());
        }

        Iterator<StoneWorkAction> options = levels.peek();
        if (!options.hasNext()) {
            levels.pop();
            if (!path.isEmpty()) path.remove(path.size() - 1);
            return false;
        }

        path.add(options.next());
        ItemStack result = crafting.withCache(() -> work.apply(input, path));
        if (!result.isEmpty()) {
            offer(result);
            if (path.size() < 4) {
                levels.push(actions.iterator());
                return false;
            }
        }
        path.remove(path.size() - 1);
        return false;
    }

    private void offer(ItemStack result) {
        // The original compares outputs by item, and accepts the first shortest path
        // for the first generator that can produce each item.
        Item item = result.getItem();
        if (registered.contains(item)) return;
        Wrapper previous = shortest.get(item);
        if (previous != null) {
            if (workCount(path) >= workCount(previous.getModes())) return;
            shortest.remove(item);
        }
        shortest.put(item, new Wrapper(input, new ArrayList<>(path), result.copy()));
    }

    private static long workCount(List<StoneWorkAction> actions) {
        return actions.stream().filter(action -> !action.getAction().equalsIgnoreCase("none")).count();
    }
}
