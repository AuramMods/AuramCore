package art.arcane.auram.client.controls;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.List;

import static org.lwjgl.glfw.GLFW.*;

final class KeyboardLayout {
    private static final float NAV = 15.45f;
    private static final float PAD = 18.8f;
    static final float WIDTH = 18.45f;
    static final float WIDTH_WITH_NUMPAD = 22.8f;
    static final float HEIGHT = 6.35f;
    private static final List<Key> KEYS = makeKeys();

    record Key(int code, String label, float x, float y, float width, float height) {
        boolean keypad() { return x >= PAD; }
        String name() { return InputConstants.Type.KEYSYM.getOrCreate(code).getName(); }
    }

    private KeyboardLayout() {}

    static List<Key> keys() { return KEYS; }

    private static List<Key> makeKeys() {
        var keys = new ArrayList<Key>();
        at(keys, GLFW_KEY_ESCAPE, "Esc", 0, 0, 1, 1);
        for (int i = 0; i < 12; i++) at(keys, GLFW_KEY_F1 + i, "F" + (i + 1), 1.5f + i + (i / 4) * .4f, 0, 1, 1);
        row(keys, NAV, 0, "Prt Sc|Scr Lk|Pause", GLFW_KEY_PRINT_SCREEN, GLFW_KEY_SCROLL_LOCK, GLFW_KEY_PAUSE);
        row(keys, 0, 1.35f, "`|1|2|3|4|5|6|7|8|9|0|-|=", GLFW_KEY_GRAVE_ACCENT, GLFW_KEY_1, GLFW_KEY_2,
                GLFW_KEY_3, GLFW_KEY_4, GLFW_KEY_5, GLFW_KEY_6, GLFW_KEY_7, GLFW_KEY_8, GLFW_KEY_9, GLFW_KEY_0,
                GLFW_KEY_MINUS, GLFW_KEY_EQUAL);
        at(keys, GLFW_KEY_BACKSPACE, "Backspace", 13, 1.35f, 2, 1);
        at(keys, GLFW_KEY_TAB, "Tab", 0, 2.35f, 1.5f, 1);
        row(keys, 1.5f, 2.35f, "Q|W|E|R|T|Y|U|I|O|P|[|]", GLFW_KEY_Q, GLFW_KEY_W, GLFW_KEY_E, GLFW_KEY_R,
                GLFW_KEY_T, GLFW_KEY_Y, GLFW_KEY_U, GLFW_KEY_I, GLFW_KEY_O, GLFW_KEY_P, GLFW_KEY_LEFT_BRACKET, GLFW_KEY_RIGHT_BRACKET);
        at(keys, GLFW_KEY_BACKSLASH, "\\", 13.5f, 2.35f, 1.5f, 1);
        at(keys, GLFW_KEY_CAPS_LOCK, "Caps Lock", 0, 3.35f, 1.75f, 1);
        row(keys, 1.75f, 3.35f, "A|S|D|F|G|H|J|K|L|;|'", GLFW_KEY_A, GLFW_KEY_S, GLFW_KEY_D, GLFW_KEY_F,
                GLFW_KEY_G, GLFW_KEY_H, GLFW_KEY_J, GLFW_KEY_K, GLFW_KEY_L, GLFW_KEY_SEMICOLON, GLFW_KEY_APOSTROPHE);
        at(keys, GLFW_KEY_ENTER, "Enter", 12.75f, 3.35f, 2.25f, 1);
        at(keys, GLFW_KEY_LEFT_SHIFT, "Shift", 0, 4.35f, 2.25f, 1);
        row(keys, 2.25f, 4.35f, "Z|X|C|V|B|N|M|,|.|/", GLFW_KEY_Z, GLFW_KEY_X, GLFW_KEY_C, GLFW_KEY_V,
                GLFW_KEY_B, GLFW_KEY_N, GLFW_KEY_M, GLFW_KEY_COMMA, GLFW_KEY_PERIOD, GLFW_KEY_SLASH);
        at(keys, GLFW_KEY_RIGHT_SHIFT, "Shift", 12.25f, 4.35f, 2.75f, 1);
        int[] bottom = {GLFW_KEY_LEFT_CONTROL, GLFW_KEY_LEFT_SUPER, GLFW_KEY_LEFT_ALT, GLFW_KEY_SPACE,
                GLFW_KEY_RIGHT_ALT, GLFW_KEY_RIGHT_SUPER, GLFW_KEY_MENU, GLFW_KEY_RIGHT_CONTROL};
        String[] labels = {"Ctrl", "Super", "Alt", "Space", "Alt", "Super", "Menu", "Ctrl"};
        float[] widths = {1.25f, 1.25f, 1.25f, 6.25f, 1.25f, 1.25f, 1.25f, 1.25f};
        float x = 0;
        for (int i = 0; i < bottom.length; i++) {
            at(keys, bottom[i], labels[i], x, 5.35f, widths[i], 1);
            x += widths[i];
        }
        row(keys, NAV, 1.35f, "Ins|Home|Pg Up", GLFW_KEY_INSERT, GLFW_KEY_HOME, GLFW_KEY_PAGE_UP);
        row(keys, NAV, 2.35f, "Del|End|Pg Dn", GLFW_KEY_DELETE, GLFW_KEY_END, GLFW_KEY_PAGE_DOWN);
        at(keys, GLFW_KEY_UP, "↑", NAV + 1, 4.35f, 1, 1);
        row(keys, NAV, 5.35f, "←|↓|→", GLFW_KEY_LEFT, GLFW_KEY_DOWN, GLFW_KEY_RIGHT);
        row(keys, PAD, 1.35f, "Num|/|*|-", GLFW_KEY_NUM_LOCK, GLFW_KEY_KP_DIVIDE, GLFW_KEY_KP_MULTIPLY, GLFW_KEY_KP_SUBTRACT);
        row(keys, PAD, 2.35f, "7|8|9", GLFW_KEY_KP_7, GLFW_KEY_KP_8, GLFW_KEY_KP_9);
        row(keys, PAD, 3.35f, "4|5|6", GLFW_KEY_KP_4, GLFW_KEY_KP_5, GLFW_KEY_KP_6);
        row(keys, PAD, 4.35f, "1|2|3", GLFW_KEY_KP_1, GLFW_KEY_KP_2, GLFW_KEY_KP_3);
        at(keys, GLFW_KEY_KP_ADD, "+", PAD + 3, 2.35f, 1, 2);
        at(keys, GLFW_KEY_KP_ENTER, "Enter", PAD + 3, 4.35f, 1, 2);
        at(keys, GLFW_KEY_KP_0, "0", PAD, 5.35f, 2, 1);
        at(keys, GLFW_KEY_KP_DECIMAL, ".", PAD + 2, 5.35f, 1, 1);
        return List.copyOf(keys);
    }

    private static void row(List<Key> keys, float x, float y, String labels, int... codes) {
        String[] names = labels.split("\\|", -1);
        for (int i = 0; i < codes.length; i++) at(keys, codes[i], names[i], x + i, y, 1, 1);
    }

    private static void at(List<Key> keys, int code, String label, float x, float y, float width, float height) {
        keys.add(new Key(code, label, x, y, width, height));
    }
}
