package art.arcane.auram.client.menu;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BooksReopenShortcutTest {
    @Test
    public void onlyAKeyboardOpeningStartsTheWindow() {
        var shortcut = new BooksReopenShortcut();
        assertFalse(shortcut.inWindow(10_000L));

        shortcut.start(10_000L);
        assertTrue(shortcut.held());
        shortcut.release();
        assertFalse(shortcut.held());
        assertTrue(shortcut.inWindow(10_000L + 499_999_999L));
        assertFalse(shortcut.inWindow(10_000L + 500_000_000L));
    }

    @Test
    public void acceptingTheSecondTapPreventsAnotherOpen() {
        var shortcut = new BooksReopenShortcut();
        shortcut.start(10_000L);
        shortcut.release();
        shortcut.consume();

        assertTrue(shortcut.held());
        shortcut.release();
        assertFalse(shortcut.held());
        assertFalse(shortcut.inWindow(10_001L));
    }
}
