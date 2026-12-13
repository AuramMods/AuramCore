package art.arcane.auram.compat.moreworldcrafting;

import com.google.common.collect.Iterables;
import it.unimi.dsi.fastutil.ints.AbstractInt2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.entity.EntityAccess;

import java.util.Iterator;
import java.util.List;
import java.util.Spliterator;
import java.util.function.Consumer;

/** Vanilla's unmodifiable visible-entity view, with optional insertion-ordered conversion candidates. */
public final class ConversionEntityView<T extends EntityAccess> implements Iterable<T> {
    private final Int2ObjectLinkedOpenHashMap<T> byId;
    private final Iterable<T> all;
    private IntLinkedOpenHashSet items;
    private IntLinkedOpenHashSet blocks;
    private long revision;

    public ConversionEntityView(Int2ObjectLinkedOpenHashMap<T> byId) {
        this.byId = byId;
        this.all = Iterables.unmodifiableIterable(byId.values());
    }

    @Override public Iterator<T> iterator() { return all.iterator(); }
    @Override public Spliterator<T> spliterator() { return all.spliterator(); }
    @Override public void forEach(Consumer<? super T> action) { all.forEach(action); }
    @Override public String toString() { return all.toString(); }

    public static Iterable<?> candidates(ServerLevel level, boolean fallingBlocks) {
        Iterable<Entity> all = level.getAllEntities();
        if (!(all instanceof ConversionEntityView<?> view) || !level.getServer().isSameThread()) return all;
        return view.candidates(fallingBlocks);
    }

    private Iterable<T> candidates(boolean fallingBlocks) {
        if (items == null) {
            items = new IntLinkedOpenHashSet();
            blocks = new IntLinkedOpenHashSet();
            rebuild();
        }
        IntLinkedOpenHashSet ids = fallingBlocks ? blocks : items;
        if (ids.isEmpty()) return List.of();
        if (ids.size() == byId.size()) return all;
        return () -> new CandidateIterator(ids.iterator());
    }

    private void rebuild() {
        items.clear();
        blocks.clear();
        var entries = byId.int2ObjectEntrySet().fastIterator();
        while (entries.hasNext()) {
            var entry = entries.next();
            add(entry.getIntKey(), entry.getValue());
        }
    }

    private void add(int id, Object value) {
        if (value instanceof ItemEntity) items.add(id);
        if (value instanceof FallingBlockEntity) blocks.add(id);
    }

    public void put(int id, Object previous, Object added) {
        if (items == null || previous == added) return;
        revision++;
        if (previous == null) add(id, added);
        else rebuild(); // An ID replacement keeps its original position.
    }

    public void remove(int id, Object removed) {
        if (items == null || removed == null) return;
        revision++;
        if (removed instanceof ItemEntity) items.remove(id);
        if (removed instanceof FallingBlockEntity) blocks.remove(id);
    }

    private final class CandidateIterator implements Iterator<T> {
        private final IntIterator ids;
        private final long initialRevision = revision;
        private Iterator<Int2ObjectMap.Entry<T>> remaining = byId.int2ObjectEntrySet().fastIterator();

        CandidateIterator(IntIterator ids) {
            this.ids = ids;
        }

        @Override public boolean hasNext() {
            return revision == initialRevision ? ids.hasNext() : remaining.hasNext();
        }

        @Override public T next() {
            if (revision != initialRevision) return remaining.next().getValue();
            int id = ids.nextInt();
            // Before handing the entity to mod code, position a vanilla fastutil cursor
            // immediately after it. If a conversion spawns or removes anything, resume
            // that live cursor, including trailing non-matches and vanilla rehash behavior.
            remaining = byId.int2ObjectEntrySet().fastIterator(new AbstractInt2ObjectMap.BasicEntry<>(id, null));
            return byId.get(id);
        }
    }
}
