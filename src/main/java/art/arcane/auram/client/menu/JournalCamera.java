package art.arcane.auram.client.menu;

import art.arcane.auram.map.client.MapAnimation;
import dev.ftb.mods.ftblibrary.ui.Panel;
import net.minecraft.util.Mth;

public final class JournalCamera {
    private static final double MIN_ZOOM = 4;
    private static final double MAX_ZOOM = 28;
    private static final double FIT_MARGIN = 24;

    private JournalCamera() {}

    public record View(double zoom, double scrollX, double scrollY) {
        public View wheel(double targetZoom, double wheel, double screenMouseX, double screenMouseY, Panel viewport) {
            // FTB shifts the panel to its scrolled origin while dispatching mouse input.
            // Use the fixed viewport origin so the camera applies the scroll only once.
            var parent = viewport.getParent();
            double mouseX = screenMouseX - parent.getX() - viewport.getPosX();
            double mouseY = screenMouseY - parent.getY() - viewport.getPosY();
            double next = Mth.clamp(MapAnimation.wheelZoom(targetZoom, wheel), MIN_ZOOM, MAX_ZOOM);
            double ratio = next / zoom;
            return new View(next, (scrollX + mouseX) * ratio - mouseX, (scrollY + mouseY) * ratio - mouseY);
        }

        public View offset(double dx, double dy) {
            return new View(zoom, scrollX + dx, scrollY + dy);
        }
    }

    public record Bounds(double left, double top, double right, double bottom) {
        public View fit(double zoom, double width, double height) {
            double horizontalMargin = Math.min(FIT_MARGIN, width / 4);
            double verticalMargin = Math.min(FIT_MARGIN, height / 4);
            double fitRatio = Math.min((width - 2 * horizontalMargin) / (right - left),
                    (height - 2 * verticalMargin) / (bottom - top));
            double next = Mth.clamp(zoom * fitRatio, MIN_ZOOM, MAX_ZOOM);
            double ratio = next / zoom;
            return new View(next, (left + right) / 2 * ratio - width / 2,
                    (top + bottom) / 2 * ratio - height / 2);
        }
    }

    public record Transition(View start, View target, long startedAt) {
        public View at(long now) {
            double progress = MapAnimation.easeOut(now - startedAt);
            if (progress == 1) return target;
            if (progress == 0) return start;
            double zoom = MapAnimation.zoomBetween(start.zoom(), target.zoom(), progress);
            double pan = start.zoom() == target.zoom() ? progress : (zoom - start.zoom()) / (target.zoom() - start.zoom());
            return new View(zoom, Mth.lerp(pan, start.scrollX(), target.scrollX()),
                    Mth.lerp(pan, start.scrollY(), target.scrollY()));
        }
    }
}
