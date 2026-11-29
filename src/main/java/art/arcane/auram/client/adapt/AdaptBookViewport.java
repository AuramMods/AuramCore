package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.protocol.Route;
import art.arcane.adapt.client.screen.AdaptScreen;
import art.arcane.adapt.client.theme.BookGeometry;
import art.arcane.adapt.client.ui.kit.UiRect;
import art.arcane.auram.client.menu.AuramMenu;

import java.util.function.Supplier;

public final class AdaptBookViewport {
    private static final int FOUR_CARD_WIDTH = 4 * 56 + 3 * 8;
    private static final int DECORATION_OVERHANG = 32;
    private static final ThreadLocal<Boolean> LAYING_OUT_EDGES = new ThreadLocal<>();

    private AdaptBookViewport() {}

    public static boolean showsBook(Object content) {
        return content instanceof AdaptScreen screen && !(screen.route() instanceof Route.Skills);
    }

    public static UiRect bounds(int width, int height) {
        int top = Math.min(AuramMenu.BAR_HEIGHT, height);
        return new UiRect(0, top, width, height - top);
    }

    public static boolean fitsFourCards(int pageWidth) {
        return pageWidth >= FOUR_CARD_WIDTH;
    }

    public static boolean isFullBleed(BookGeometry geometry) {
        var book = geometry.book();
        return book.x0() == 0 && book.y0() == AuramMenu.BAR_HEIGHT
                && book.x1() == geometry.screenWidth() && book.y1() == geometry.screenHeight();
    }

    public static <T> T placeDecorations(BookGeometry geometry, Supplier<T> place) {
        if (!isFullBleed(geometry) || Boolean.TRUE.equals(LAYING_OUT_EDGES.get())) {
            return place.get();
        }
        LAYING_OUT_EDGES.set(true);
        try {
            return place.get();
        } finally {
            LAYING_OUT_EDGES.remove();
        }
    }

    public static int decorationInset(int inset) {
        // Accept sprites that straddle an edge. The book render clip crops them to the viewport.
        return Boolean.TRUE.equals(LAYING_OUT_EDGES.get()) ? -DECORATION_OVERHANG : inset;
    }
}
