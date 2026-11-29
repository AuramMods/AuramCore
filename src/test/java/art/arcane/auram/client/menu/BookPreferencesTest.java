package art.arcane.auram.client.menu;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BookPreferencesTest {
    @Rule public final TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void movingPinnedBooksSwapsSlotsAndPersists() throws Exception {
        var file = directory.newFolder().toPath().resolve("books.json");
        var preferences = new BookPreferences(file);
        preferences.pin(0, "lexicon");
        preferences.pin(8, "hermetica");
        preferences.pin(8, "lexicon");
        preferences.unpin(0);

        var reloaded = new BookPreferences(file);
        assertNull(reloaded.pinned(0));
        assertEquals("lexicon", reloaded.pinned(8));
    }

    @Test
    public void openingTheSameBookAgainMovesItToTheFront() throws Exception {
        var file = directory.newFolder().toPath().resolve("books.json");
        var preferences = new BookPreferences(file);
        preferences.opened("lexicon");
        preferences.opened("hermetica");
        preferences.opened("lexicon");

        var reloaded = new BookPreferences(file);
        assertEquals(List.of("lexicon", "hermetica"), reloaded.recent());
        assertEquals("lexicon", reloaded.lastOpened());
    }
}
