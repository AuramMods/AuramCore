package art.arcane.auram.client.search;

import org.junit.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class CreativeResultListTest {
    @Test
    public void replacesBroadResultsWithoutLeavingOldItemsOrReorderingNewOnes() {
        var items = new CreativeResultList<Integer>();
        items.addAll(IntStream.range(0, 40_000).boxed().toList());
        items.clear();
        assertTrue(items.isEmpty());

        var filtered = List.of(4, 1, 2, 4);
        items.addAll(filtered);
        assertEquals(filtered, items);
        assertEquals(Integer.valueOf(1), items.get(1));
        items.clear();
        items.clear();
        assertTrue(items.isEmpty());
    }

    @Test(expected = NullPointerException.class)
    public void stillRejectsNullEntries() {
        new CreativeResultList<>().add(null);
    }
}
