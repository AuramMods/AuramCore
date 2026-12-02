package art.arcane.auram.client.controls;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class KeyboardLayoutTest {
    @Test
    public void fullAndCompactLayoutsHaveDistinctInBoundsKeys() {
        var keys = KeyboardLayout.keys();
        assertEquals(104, keys.size());
        assertEquals(104, keys.stream().map(KeyboardLayout.Key::code).distinct().count());
        assertEquals(17, keys.stream().filter(KeyboardLayout.Key::keypad).count());
        for (int i = 0; i < keys.size(); i++) {
            var first = keys.get(i);
            assertTrue(first.x() + first.width() <= (first.keypad() ? KeyboardLayout.WIDTH_WITH_NUMPAD : KeyboardLayout.WIDTH) + .001f);
            assertTrue(first.y() + first.height() <= KeyboardLayout.HEIGHT + .001f);
            for (var second : keys.subList(i + 1, keys.size())) {
                assertTrue(first.label() + " overlaps " + second.label(),
                        first.x() + first.width() <= second.x() + .001f || second.x() + second.width() <= first.x() + .001f
                                || first.y() + first.height() <= second.y() + .001f || second.y() + second.height() <= first.y() + .001f);
            }
        }
    }
}
