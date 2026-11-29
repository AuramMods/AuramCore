package art.arcane.auram.client.menu;

final class BooksReopenShortcut {
    private long openedAt;
    private boolean armed;
    private boolean held;

    void start(long now) {
        openedAt = now;
        armed = true;
        held = true;
    }

    boolean held() {
        return held;
    }

    boolean inWindow(long now) {
        return armed && now - openedAt < MenuMotion.FADE_NANOS;
    }

    void consume() {
        armed = false;
        held = true;
    }

    void release() {
        held = false;
    }
}
