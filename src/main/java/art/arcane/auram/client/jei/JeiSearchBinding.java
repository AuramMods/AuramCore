package art.arcane.auram.client.jei;

import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.core.search.ISearchStorage;
import mezz.jei.core.search.PrefixedSearchable;
import mezz.jei.gui.ingredients.IListElement;
import mezz.jei.gui.ingredients.IListElementInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** The prepared postings have no live handles. Each filter binds its own elements by type and subtype UID. */
public final class JeiSearchBinding {
    private final long revision = JeiSearchCatalog.revision();
    long revision() { return revision; }

    private final JeiSearchDocuments catalog = JeiSearchCatalog.prepared();
    private final Map<ITypedIngredient<?>, JeiSearchDocuments.Id> ids = new IdentityHashMap<>();
    private final Map<JeiSearchDocuments.Id, Map<Character, Set<String>>> observed = new LinkedHashMap<>();

    public void identify(ITypedIngredient<?> typed, Object uid) {
        if (uid instanceof String value) ids.put(typed, new JeiSearchDocuments.Id(typed.getType().getUid(), value));
    }

    public ISearchStorage<IListElement<?>> storage(char field, ISearchStorage<IListElement<?>> original) {
        return new Field(field, original);
    }

    public Collection<String> bind(PrefixedSearchable<IListElementInfo<?>, IListElement<?>> searchable,
                                   IListElementInfo<?> info, Collection<String> live) {
        var id = ids.get(info.getTypedIngredient());
        if (id == null || !(searchable.getSearchStorage() instanceof Field field)) return live;
        var document = catalog == null ? null : catalog.rows.get(id);
        var expected = document == null ? null : document.getOrDefault(field.prefix, Set.of());
        Set<String> terms = Set.copyOf(live);
        boolean matches = expected != null && expected.equals(terms);
        observed.computeIfAbsent(id, ignored -> new HashMap<>()).put(field.prefix, matches ? expected : terms);
        if (expected == null || expected.isEmpty()) return live;
        if (!matches && !terms.containsAll(expected)) return live;
        field.bound.computeIfAbsent(id, ignored -> new ArrayList<>(1)).add(info.getElement());
        // Forge tooltips and plugin aliases often extend the title document without removing
        // any existing terms. Only these additions need live postings.
        return matches ? List.of() : terms.stream().filter(term -> !expected.contains(term)).toList();
    }

    Map<JeiSearchDocuments.Id, Map<Character, Set<String>>> snapshot() {
        Map<JeiSearchDocuments.Id, Map<Character, Set<String>>> copy = new LinkedHashMap<>();
        observed.forEach((id, fields) -> copy.put(id, Map.copyOf(fields)));
        return copy;
    }

    private final class Field implements ISearchStorage<IListElement<?>> {
        final char prefix;
        final ISearchStorage<IListElement<?>> delta;
        final Map<JeiSearchDocuments.Id, List<IListElement<?>>> bound = new HashMap<>();

        Field(char prefix, ISearchStorage<IListElement<?>> delta) {
            this.prefix = prefix;
            this.delta = delta;
        }

        @Override public void put(String term, IListElement<?> value) { delta.put(term, value); }

        @Override public void getSearchResults(String token, Consumer<Collection<IListElement<?>>> consumer) {
            delta.getSearchResults(token, consumer);
            var index = catalog == null ? null : catalog.fields.get(prefix);
            if (index == null || bound.isEmpty()) return;
            Set<IListElement<?>> results = Collections.newSetFromMap(new IdentityHashMap<>());
            index.getSearchResults(token, ids -> {
                for (var id : ids) {
                    var elements = bound.get(id);
                    if (elements != null) results.addAll(elements);
                }
            });
            consumer.accept(results);
        }

        @Override public void getAllElements(Consumer<Collection<IListElement<?>>> consumer) {
            delta.getAllElements(consumer);
            bound.values().forEach(consumer);
        }

        @Override public String statistics() { return delta.statistics() + ", prepared=" + bound.size(); }
    }
}
