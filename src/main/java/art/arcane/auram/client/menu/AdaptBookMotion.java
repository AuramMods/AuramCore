package art.arcane.auram.client.menu;

import art.arcane.adapt.api.client.AdaptClientApi;
import art.arcane.adapt.client.screen.AdaptScreen;
import art.arcane.adapt.client.screen.AdaptationScreen;
import art.arcane.adapt.client.screen.SkillScreen;
import art.arcane.adapt.client.screen.SkillsScreen;
import art.arcane.adapt.client.ui.MinecraftUiDraw;
import art.arcane.adapt.client.ui.kit.UiFrame;
import art.arcane.auram.client.GuiLayerComposite;
import art.arcane.auram.mixin.adapt.AdaptScreenAccess;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

public final class AdaptBookMotion {
    private static final AdaptBookLayer LAYER = new AdaptBookLayer();
    private static AdaptBookAnimation.Anchor clickedNode;
    private static Opening opening;
    private static Closing closing;

    private AdaptBookMotion() {}

    static void fromNode(double x, double y, double radius, Runnable open) {
        clickedNode = new AdaptBookAnimation.Anchor(x, y, radius);
        try {
            open.run();
        } finally {
            clickedNode = null;
        }
    }

    static void screenChange(Screen current, Screen next) {
        var old = current == null ? null : MenuIntegrations.skillContent(current);
        var target = next == null ? null : MenuIntegrations.skillContent(next);
        long now = System.nanoTime();
        var previous = opening;
        opening = null;
        closing = null;
        if (!GuiLayerComposite.ready()) return;
        if (old instanceof SkillsScreen && isPage(target) && motionEnabled((AdaptScreen) target)) {
            opening = new Opening(next, clickedNode, now);
        } else if (isPage(old) && target instanceof SkillsScreen && motionEnabled((AdaptScreen) old)) {
            var frame = previous != null && previous.screen() == current
                    ? previous.at(current.width, current.height, now) : AdaptBookAnimation.FULL;
            if (frame.opacity() > 0) {
                closing = new Closing(next, (AdaptScreen) old, frame, now);
            }
        } else {
            LAYER.close();
        }
    }

    private static boolean isPage(Object screen) {
        return screen instanceof SkillScreen || screen instanceof AdaptationScreen;
    }

    private static boolean motionEnabled(AdaptScreen page) {
        return !((AdaptScreenAccess) page).auram$router().themes().still(page.motion());
    }

    static boolean opening(Screen screen) {
        return opening != null && opening.screen() == screen
                && opening.at(screen.width, screen.height, System.nanoTime()).opacity() < 1;
    }

    public static void drawOpening(Screen screen, GuiGraphics graphics, Runnable normal, Runnable animated) {
        if (opening == null || opening.screen() != screen) {
            normal.run();
            return;
        }
        var frame = opening.at(graphics.guiWidth(), graphics.guiHeight(), System.nanoTime());
        if (frame.opacity() >= 1) {
            opening = null;
            LAYER.close();
            normal.run();
        } else if (frame.opacity() > 0) {
            LAYER.draw(graphics, frame, animated);
        }
    }

    static boolean drawClosing(Screen screen, GuiGraphics graphics) {
        var transition = closing;
        if (transition == null || transition.screen() != screen) return false;
        var book = transition.book();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        var frame = AdaptBookAnimation.closing(transition.start(), width, AuramMenu.BAR_HEIGHT, height,
                System.nanoTime() - transition.startedAt());
        if (frame.opacity() <= 0 || book.width() != width || book.height() != height) {
            closing = null;
            LAYER.close();
            return false;
        }
        LAYER.draw(graphics, frame, () -> {
            var draw = transition.draw().bind(graphics);
            draw.legacyPalette(book.theme().legacyColours());
            try {
                // Paint the outgoing widgets on their existing layout without running their
                // input or screen lifecycle again. Adapt's own decoration clock stays live.
                AdaptClientApi.rendering().draw(() -> book.root().render(new UiFrame(draw, book.theme(),
                        book.motion(), -1, -1, null, null, null, false)));
            } finally {
                draw.legacyPalette(null);
            }
        });
        return true;
    }

    static void reset() {
        opening = null;
        closing = null;
        LAYER.close();
    }

    private record Opening(Screen screen, AdaptBookAnimation.Anchor anchor, long startedAt) {
        AdaptBookAnimation.Frame at(int width, int height, long now) {
            return AdaptBookAnimation.opening(anchor, width, AuramMenu.BAR_HEIGHT, height, now - startedAt);
        }
    }

    private record Closing(Screen screen, AdaptScreen book, AdaptBookAnimation.Frame start, long startedAt,
                           MinecraftUiDraw draw) {
        Closing(Screen screen, AdaptScreen book, AdaptBookAnimation.Frame start, long startedAt) {
            this(screen, book, start, startedAt, new MinecraftUiDraw());
        }
    }
}
