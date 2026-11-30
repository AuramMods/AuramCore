package art.arcane.auram.client.search;

import net.minecraft.core.NonNullList;

import java.util.ArrayList;
import java.util.List;

/** The creative menu's resizable item list is cleared whenever the search or tab changes. */
public final class CreativeResultList<E> extends NonNullList<E> {
    private final List<E> items;

    public CreativeResultList() {
        this(new ArrayList<>());
    }

    private CreativeResultList(List<E> items) {
        super(items, null);
        this.items = items;
    }

    @Override
    public void clear() {
        // NonNullList's resizable default removes items from the front one at a time.
        items.clear();
    }
}
