package art.arcane.auram.client.origin;

import art.arcane.auram.client.menu.MenuGlass;
import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginApi;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.OriginStart;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

final class OriginScreen extends Screen {
    private static final ResourceLocation LOGO = new ResourceLocation(Auram.MODID, "branding/icon.png");
    private static final ResourceLocation GLOW = new ResourceLocation(Auram.MODID, "textures/gui/origins/glow.png");
    private static final Component SUBTITLE = Component.translatable("gui.auram.origin.new_beginning");
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(OriginStart.HOLD_MILLIS);
    private static final long OPEN_NANOS = TimeUnit.MILLISECONDS.toNanos(280);
    private static final long CLOSE_NANOS = TimeUnit.MILLISECONDS.toNanos(180);
    private static final long COLOR_NANOS = TimeUnit.MILLISECONDS.toNanos(300);
    private static final long PHOTO_NANOS = TimeUnit.MILLISECONDS.toNanos(240);
    private static final long RELEASE_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static final long SLIDE_NANOS = TimeUnit.MILLISECONDS.toNanos(2800);
    private static final long SLIDE_FADE_NANOS = TimeUnit.MILLISECONDS.toNanos(720);
    private static final long REVEAL_NANOS = TimeUnit.MILLISECONDS.toNanos(450);
    private static final int DEFAULT_ACCENT = 0x3f827a;
    private static final int CARD_RADIUS = 10;
    private static final int CARD_WIDTH = 114;
    private static final int CARD_HEIGHT = 70;
    private static final int CARD_GAP = 12;

    private final MenuGlass glass = new MenuGlass();
    private final Map<ResourceLocation, CardPreview> previews = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> artwork = new HashMap<>();
    private List<OriginNetwork.Card> knownChoices = List.of();
    private List<OriginNetwork.Card> slides = List.of();
    private long slidesStartedAt;
    private int accentFrom = DEFAULT_ACCENT;
    private int accentTarget = DEFAULT_ACCENT;
    private long accentChangedAt;
    private OriginDialog dialog;
    private OriginNetwork.Card choice;
    private long revealDrawnAt;
    private boolean revealReported;
    private long dialogChangedAt;
    private boolean closingDialog;
    private float closingFrom;
    private boolean holding;
    private long holdStarted;
    private long releasedAt;
    private float releasedProgress;
    private boolean submitted;
    private boolean retry;
    private int rowOffset;

    OriginScreen() {
        super(SUBTITLE);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        rowOffset = Math.min(rowOffset, maxScroll());
        var state = OriginClient.state();
        if (state != null && state.revealed() != null) stateChanged(state);
    }

    @Override
    public void onClose() {
        if (dialog != null) {
            closeDialog();
        } else if (minecraft != null) {
            minecraft.setScreen(new PauseScreen(true));
        }
    }

    @Override
    public void removed() {
        cancelHold();
        dialog = null;
        choice = null;
        revealDrawnAt = 0;
        revealReported = false;
        closingDialog = false;
        submitted = false;
        retry = false;
        releasedProgress = 0;
        previews.clear();
        artwork.clear();
        knownChoices = List.of();
        slides = List.of();
        accentFrom = DEFAULT_ACCENT;
        accentTarget = DEFAULT_ACCENT;
        glass.close();
    }

    void stateChanged(OriginNetwork.State state) {
        switch (state.status()) {
            case HOLDING -> {
                if (holding && !submitted && holdStarted == 0) holdStarted = System.nanoTime();
            }
            case PREPARING -> {
                if (state.resetting()) return;
                holding = false;
                submitted = true;
                if (state.revealed() != null) reveal(state);
            }
            case TRY_AGAIN -> {
                if (submitted) {
                    releasedProgress = 1;
                    releasedAt = System.nanoTime();
                }
                holding = false;
                holdStarted = 0;
                submitted = false;
                if (choice != null && dialog != null && !choice.equals(dialog.card())) {
                    dialog = new OriginDialog(choice);
                }
                revealDrawnAt = 0;
                revealReported = false;
                retry = dialog != null;
            }
            case READY -> {}
        }
    }

    private void reveal(OriginNetwork.State state) {
        var revealed = state.revealed();
        if (dialog != null && revealed.equals(dialog.card())) return;
        choice = state.choices().stream().filter(OriginScreen::isRandom).findFirst().orElse(null);
        if (dialog == null) dialogChangedAt = System.nanoTime();
        dialog = new OriginDialog(revealed);
        closingDialog = false;
        retry = false;
        revealDrawnAt = 0;
        revealReported = false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        finishDialogClose(now);
        if (holding && !commitIfComplete(now)) {
            if (!minecraft.isWindowActive() || GLFW.glfwGetMouseButton(
                    minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS
                    || !dialogLayout(now).isStartAt(mouseX, mouseY)) {
                cancelHold();
            }
        }
        updateCarousel(now);
        var hovered = dialog == null ? cardAt(mouseX, mouseY) : null;
        updatePreviews(hovered, now);
        int target = dialog != null ? dialog.card().color() : hovered != null ? hovered.color() : DEFAULT_ACCENT;
        int accent = accent(now, target & 0xffffff);
        glass.drawWhole(minecraft, graphics, width, height);
        graphics.fillGradient(0, 0, width, height,
                0x84000000 | OriginDialog.tint(accent, 0.38F),
                0xd0000000 | OriginDialog.tint(accent, 0.13F));
        if (dialog == null) {
            drawPicker(graphics, hovered, now, accent);
        } else {
            var card = dialog.card();
            boolean revealed = submitted && choice != null && isRandom(choice) && !isRandom(card);
            var scene = isRandom(card) ? randomScene(card, now) : new OriginDialog.Scene(card, new OriginDialog.Artwork(artwork(card)));
            float progress = submitted ? 1 : displayProgress(now);
            dialog.render(graphics, font, dialogLayout(now), scene, dialogReveal(now), progress,
                    revealed ? 0 : progress, submitted, retry, accent,
                    closingDialog ? Integer.MIN_VALUE : mouseX, closingDialog ? Integer.MIN_VALUE : mouseY);
            if (revealed && !revealReported && minecraft.screen == this && minecraft.getOverlay() == null && dialogReveal(now) >= 1) {
                if (revealDrawnAt == 0) revealDrawnAt = now;
                else if (now - revealDrawnAt >= REVEAL_NANOS) {
                    revealReported = send(OriginNetwork.Action.REVEAL_SEEN, card);
                }
            }
        }
    }

    private int accent(long now, int target) {
        int current = OriginShapes.blend(accentFrom, accentTarget, eased(now - accentChangedAt, COLOR_NANOS));
        if (target != accentTarget) {
            accentFrom = current;
            accentTarget = target;
            accentChangedAt = now;
        }
        return current;
    }

    private void drawPicker(GuiGraphics graphics, OriginNetwork.Card hovered, long now, int accent) {
        int logoSize = Mth.clamp(height / 6, 26, 54);
        int logoY = Math.max(7, height / 10);
        int logoX = (width - logoSize) / 2;
        int text = 0xff000000 | OriginShapes.blend(accent, 0xffffff, 0.70F);
        OriginDialog.blit(graphics, LOGO, logoX, logoY, logoSize, logoSize,
                0, 0, 256, 256, 256, 256, OriginShapes.blend(accent, 0xffffff, 0.14F), 1);
        graphics.drawCenteredString(font, SUBTITLE, width / 2, logoY + logoSize + 9, text);

        int top = cardTop(height);
        List<OriginNetwork.Card> cards = cards();
        if (cards.isEmpty()) {
            var state = OriginClient.state();
            if (state != null && state.total() > 0) {
                drawPreparation(graphics, top, text, accent, state.prepared(), state.total());
            } else {
                graphics.drawCenteredString(font, Component.translatable("gui.auram.origin.loading"),
                        width / 2, top + 12, text);
            }
            return;
        }
        graphics.enableScissor(0, top - 15, width, Math.max(top - 15, height - 12));
        for (int index = rowOffset * columns(width); index < cards.size(); index++) {
            OriginNetwork.Card card = cards.get(index);
            var bounds = cardBounds(width, height, cards.size(), index);
            if (bounds.y() >= height - 12) break;
            boolean active = card == hovered;
            if (active) {
                glow(graphics, bounds.x() - 34, bounds.y() - 28, CARD_WIDTH + 68, CARD_HEIGHT + 56,
                        accent, 0.43F);
            }
            OriginShapes.gradient(graphics, bounds, CARD_RADIUS,
                    0xff000000 | OriginDialog.tint(accent, active ? 0.33F : 0.25F),
                    0xff000000 | OriginDialog.tint(accent, 0.12F));
            var preview = previews.get(card.id());
            float opacity = preview == null ? 0 : preview.opacity(now);
            if (opacity > 0) {
                var photos = isRandom(card) ? randomScene(card, now).artwork() : new OriginDialog.Artwork(preview.artwork);
                preview.draw(graphics, photos, bounds, now, accent, opacity);
            }
            OriginShapes.outline(graphics, bounds, CARD_RADIUS, (active ? 0xee : 0x8a) << 24 | accent);
            if (opacity < 1) {
                OriginDialog.blit(graphics, card.icon(), bounds.x() + (CARD_WIDTH - 32) / 2, bounds.y() + 9, 32, 32,
                        0, 0, 32, 32, 32, 32, 0xffffff, 1 - opacity);
            }
            graphics.drawCenteredString(font, Component.translatable(card.nameKey()),
                    bounds.x() + CARD_WIDTH / 2, bounds.y() + 49, text);
        }
        graphics.disableScissor();
    }

    private void drawPreparation(GuiGraphics graphics, int top, int text, int accent, int prepared, int total) {
        float fraction = Mth.clamp(prepared / (float) total, 0, 1);
        graphics.drawCenteredString(font, Component.translatable("gui.auram.origin.preparing_origins",
                Math.round(fraction * 100), prepared, total), width / 2, top + 12, text);
        int barWidth = Math.min(176, Math.max(0, width - 24));
        int left = (width - barWidth) / 2;
        int y = top + 28;
        graphics.fill(left, y, left + barWidth, y + 3, 0xff000000 | OriginDialog.tint(accent, 0.28F));
        graphics.fill(left, y, left + Math.round(barWidth * fraction), y + 3, 0xff000000 | accent);
    }

    private void updatePreviews(OriginNetwork.Card hovered, long now) {
        if (!slides.isEmpty()) {
            previews.computeIfAbsent(OriginApi.RANDOM, id -> new CardPreview(artwork(slides.get(0))));
        }
        if (hovered != null) {
            previews.computeIfAbsent(hovered.id(), id -> new CardPreview(artwork(hovered)));
        }
        previews.forEach((id, preview) -> preview.hover(
                OriginApi.RANDOM.equals(id) ? !slides.isEmpty() : hovered != null && id.equals(hovered.id()), now));
    }

    private ResourceLocation artwork(OriginNetwork.Card card) {
        if (!artwork.containsKey(card.id())) {
            var image = OriginDialog.artworkFor(card);
            artwork.put(card.id(), minecraft.getResourceManager().getResource(image).isPresent() ? image : null);
        }
        return artwork.get(card.id());
    }

    private void updateCarousel(long now) {
        var choices = cards();
        if (choices.equals(knownChoices)) return;
        knownChoices = choices;
        slides = choices.stream().filter(card -> !isRandom(card) && artwork(card) != null).toList();
        slidesStartedAt = now;
        previews.remove(OriginApi.RANDOM);
    }

    private OriginDialog.Scene randomScene(OriginNetwork.Card card, long now) {
        if (slides.isEmpty()) return new OriginDialog.Scene(card, new OriginDialog.Artwork(null));
        long elapsed = Math.max(0, now - slidesStartedAt);
        int index = (int) (elapsed / SLIDE_NANOS % slides.size());
        var current = slides.get(index);
        if (slides.size() == 1) return new OriginDialog.Scene(current, new OriginDialog.Artwork(artwork(current)));
        var next = slides.get((index + 1) % slides.size());
        float mix = eased(elapsed % SLIDE_NANOS - (SLIDE_NANOS - SLIDE_FADE_NANOS), SLIDE_FADE_NANOS);
        return new OriginDialog.Scene(mix < 0.5F ? current : next, new OriginDialog.Artwork(artwork(current), artwork(next), mix));
    }

    private static boolean isRandom(OriginNetwork.Card card) {
        return OriginApi.RANDOM.equals(card.id());
    }

    private static float eased(long elapsed, long duration) {
        float t = Mth.clamp((float) elapsed / duration, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static final class CardPreview {
        private final ResourceLocation artwork;
        private boolean hovered;
        private float from;
        private long changedAt;
        private long panStartedAt;
        private double phaseX;
        private double phaseY;

        CardPreview(ResourceLocation artwork) {
            this.artwork = artwork;
        }

        void hover(boolean active, long now) {
            if (active == hovered || artwork == null) return;
            from = opacity(now);
            if (active && from == 0) {
                var random = ThreadLocalRandom.current();
                phaseX = random.nextDouble(2 * Math.PI);
                phaseY = random.nextDouble(2 * Math.PI);
                panStartedAt = now;
            }
            hovered = active;
            changedAt = now;
        }

        float opacity(long now) {
            return Mth.lerp(eased(now - changedAt, PHOTO_NANOS), from, hovered ? 1 : 0);
        }

        void draw(GuiGraphics graphics, OriginDialog.Artwork photos, OriginDialog.Bounds bounds, long now, int accent, float opacity) {
            float aspect = (float) bounds.width() / bounds.height();
            float cropWidth = 0.46F * Math.min(OriginDialog.ART_WIDTH, OriginDialog.ART_HEIGHT * aspect);
            float spanU = cropWidth / OriginDialog.ART_WIDTH;
            float spanV = cropWidth / aspect / OriginDialog.ART_HEIGHT;
            double seconds = (now - panStartedAt) / 1_000_000_000.0;
            float x = (float) (0.5 + 0.34 * Math.sin(phaseX + seconds * 0.24));
            float y = (float) (0.5 + 0.30 * Math.sin(phaseY + seconds * 0.19));
            photos.draw(graphics, bounds, CARD_RADIUS,
                    (1 - spanU) * x, (1 - spanV) * y, spanU, spanV, opacity, 1.75F * cropWidth / bounds.width());
            OriginShapes.gradient(graphics, bounds, CARD_RADIUS,
                    OriginDialog.fade(0x36000000 | OriginDialog.tint(accent, 0.22F), opacity),
                    OriginDialog.fade(0xdc000000 | OriginDialog.tint(accent, 0.11F), opacity));
        }
    }

    static void glow(GuiGraphics graphics, int x, int y, int w, int h, int rgb, float strength) {
        OriginDialog.blit(graphics, GLOW, x, y, w, h, 0, 0, 128, 128, 128, 128, rgb, strength);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return false;
        long now = System.nanoTime();
        finishDialogClose(now);
        if (dialog != null) {
            if (closingDialog || submitted) return true;
            var layout = dialogLayout(now);
            if (layout.isCloseAt(x, y)) closeDialog();
            else if (layout.isStartAt(x, y) && !holding && send(OriginNetwork.Action.BEGIN, choice)) {
                retry = false;
                holding = true;
                holdStarted = 0;
            }
            return true;
        }
        var state = OriginClient.state();
        if (state != null && state.status() == OriginNetwork.Status.PREPARING) return true;
        var card = cardAt(x, y);
        if (card == null) return false;
        choice = card;
        dialog = new OriginDialog(card);
        releasedProgress = 0;
        closingDialog = false;
        dialogChangedAt = now;
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !holding) return false;
        if (!commitIfComplete(System.nanoTime())) cancelHold();
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !holding) return false;
        long now = System.nanoTime();
        if (!dialogLayout(now).isStartAt(x, y) && !commitIfComplete(now)) cancelHold();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        if (dialog == null && !submitted) {
            rowOffset = Mth.clamp(rowOffset - (int) Math.signum(amount), 0, maxScroll());
        }
        return true;
    }

    private int maxScroll() {
        int columns = columns(width);
        int rows = (cards().size() + columns - 1) / columns;
        int fit = Math.max(1, (height - 12 - cardTop(height) + CARD_GAP) / (CARD_HEIGHT + CARD_GAP));
        return Math.max(0, rows - fit);
    }

    private void closeDialog() {
        if (closingDialog || submitted) return;
        cancelHold();
        long now = System.nanoTime();
        closingFrom = dialogReveal(now);
        dialogChangedAt = now;
        closingDialog = true;
        retry = false;
    }

    private void finishDialogClose(long now) {
        if (closingDialog && now - dialogChangedAt >= CLOSE_NANOS) {
            closingDialog = false;
            dialog = null;
            choice = null;
        }
    }

    private float dialogReveal(long now) {
        long duration = closingDialog ? CLOSE_NANOS : OPEN_NANOS;
        float time = Mth.clamp((float) (now - dialogChangedAt) / duration, 0, 1);
        if (closingDialog) return closingFrom * (1 - time * time);
        float remaining = 1 - time;
        return 1 - remaining * remaining * remaining;
    }

    private OriginDialog.Layout dialogLayout(long now) {
        return OriginDialog.layout(width, height, dialogReveal(now));
    }

    private void cancelHold() {
        if (holding && dialog != null) {
            long now = System.nanoTime();
            releasedProgress = displayProgress(now);
            releasedAt = now;
            send(OriginNetwork.Action.CANCEL, choice);
        }
        holding = false;
        holdStarted = 0;
    }

    private boolean commitIfComplete(long now) {
        if (holdProgress(now) < 1 || !send(OriginNetwork.Action.CONFIRM, choice)) return false;
        holding = false;
        submitted = true;
        return true;
    }

    private float holdProgress(long now) {
        return holdStarted == 0 ? 0 : Mth.clamp((float) (now - holdStarted) / HOLD_NANOS, 0, 1);
    }

    private float displayProgress(long now) {
        float t = Mth.clamp((float) (now - releasedAt) / RELEASE_NANOS, 0, 1);
        float decay = (float) ((Math.pow(2, -8 * t) - 1.0 / 256) / (1 - 1.0 / 256));
        return Math.max(holdProgress(now), releasedProgress * decay);
    }

    private boolean send(OriginNetwork.Action action, OriginNetwork.Card card) {
        return minecraft != null && minecraft.getConnection() != null
                && OriginNetwork.choose(minecraft.getConnection().getConnection(), action, card.id());
    }

    private static List<OriginNetwork.Card> cards() {
        var state = OriginClient.state();
        return state == null ? List.of() : state.choices();
    }

    private OriginNetwork.Card cardAt(double x, double y) {
        List<OriginNetwork.Card> cards = cards();
        if (y < cardTop(height) || y >= height - 12) return null;
        for (int i = rowOffset * columns(width); i < cards.size(); i++) {
            if (cardBounds(width, height, cards.size(), i).contains(x, y, CARD_RADIUS)) return cards.get(i);
        }
        return null;
    }

    private static int columns(int width) {
        return Math.max(1, (width - 24 + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
    }

    private static int cardTop(int height) {
        return Math.max(70, height / 2 - 16);
    }

    private OriginDialog.Bounds cardBounds(int w, int h, int size, int index) {
        int columns = columns(w);
        int row = index / columns;
        int inRow = Math.min(columns, size - row * columns);
        int x = (w - (inRow * CARD_WIDTH + (inRow - 1) * CARD_GAP)) / 2 + index % columns * (CARD_WIDTH + CARD_GAP);
        int y = cardTop(h) + (row - rowOffset) * (CARD_HEIGHT + CARD_GAP);
        return new OriginDialog.Bounds(x, y, CARD_WIDTH, CARD_HEIGHT);
    }
}
