package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.OriginStart;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.concurrent.TimeUnit;

final class OriginScreen extends Screen {
    private static final ResourceLocation LOGO = new ResourceLocation(Auram.MODID, "branding/icon.png");
    private static final ResourceLocation GLOW = new ResourceLocation(Auram.MODID, "textures/gui/origins/glow.png");
    private static final Component SUBTITLE = Component.translatable("gui.auram.origin.new_beginning");
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(OriginStart.HOLD_MILLIS);
    private static final long OPEN_NANOS = TimeUnit.MILLISECONDS.toNanos(280);
    private static final long CLOSE_NANOS = TimeUnit.MILLISECONDS.toNanos(180);
    private static final int CARD_WIDTH = 114;
    private static final int CARD_HEIGHT = 70;
    private static final int CARD_GAP = 12;

    private final MenuGlass glass = new MenuGlass();
    private OriginDialog dialog;
    private boolean hasArtwork;
    private long dialogChangedAt;
    private boolean closingDialog;
    private float closingFrom;
    private boolean holding;
    private long holdStarted;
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
        closingDialog = false;
        submitted = false;
        retry = false;
        glass.close();
    }

    void stateChanged(OriginNetwork.State state) {
        switch (state.status()) {
            case HOLDING -> {
                if (holding && !submitted && holdStarted == 0) holdStarted = System.nanoTime();
            }
            case PREPARING -> {
                holding = false;
                submitted = true;
            }
            case TRY_AGAIN -> {
                holding = false;
                holdStarted = 0;
                submitted = false;
                retry = dialog != null;
            }
            case READY -> {}
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        finishDialogClose(now);
        if (holding && !submitted) {
            if (!minecraft.isWindowActive() || GLFW.glfwGetMouseButton(
                    minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS
                    || !dialogLayout(now).start().contains(mouseX, mouseY)) {
                cancelHold();
            } else if (holdProgress(now) >= 1 && send(OriginNetwork.Action.CONFIRM, dialog.card())) {
                holding = false;
                submitted = true;
            }
        }
        drawOriginScene(graphics, width, height, mouseX, mouseY);
        if (dialog != null) {
            dialog.render(graphics, font, dialogLayout(now), hasArtwork, dialogReveal(now),
                    submitted ? 1 : holdProgress(now), submitted, retry,
                    closingDialog ? Integer.MIN_VALUE : mouseX, closingDialog ? Integer.MIN_VALUE : mouseY);
        }
    }

    private void drawOriginScene(GuiGraphics graphics, int w, int h, int mouseX, int mouseY) {
        Minecraft client = Minecraft.getInstance();
        glass.drawWhole(client, graphics, w, h);
        graphics.fillGradient(0, 0, w, h, 0x700b041a, 0xd2050613);
        int logoSize = Mth.clamp(h / 6, 26, 54);
        int logoY = Math.max(7, h / 10);
        int logoX = (w - logoSize) / 2;
        OriginDialog.blit(graphics, LOGO, logoX, logoY, logoSize, logoSize,
                0, 0, 256, 256, 256, 256, 0xffffff, 1);
        graphics.drawCenteredString(client.font, SUBTITLE, w / 2, logoY + logoSize + 9, 0xffdfcce9);

        int cardTop = cardTop(h);
        List<OriginNetwork.Card> cards = cards();
        if (cards.isEmpty()) {
            graphics.drawCenteredString(client.font, Component.translatable("gui.auram.origin.loading"),
                    w / 2, cardTop + 12, 0xffdfcce9);
        }
        graphics.enableScissor(0, cardTop - 15, w, Math.max(cardTop - 15, h - 12));
        for (int index = rowOffset * columns(w); index < cards.size(); index++) {
            OriginNetwork.Card card = cards.get(index);
            var bounds = cardBounds(w, h, cards.size(), index);
            if (bounds.y() >= h - 12) break;
            boolean active = dialog == null && bounds.contains(mouseX, mouseY);
            if (active) {
                glow(graphics, bounds.x() - 46, bounds.y() - 31, CARD_WIDTH + 92, CARD_HEIGHT + 62,
                        card.color(), 0.43F);
            }
            int edge = (active ? 0xdd : 0x66) << 24 | card.color() & 0xffffff;
            graphics.fillGradient(bounds.x() + 1, bounds.y() + 1, bounds.right() - 1, bounds.bottom() - 1,
                    active ? 0xff284052 : 0xf41c2534, 0xfb0d1020);
            graphics.renderOutline(bounds.x(), bounds.y(), CARD_WIDTH, CARD_HEIGHT, edge);
            OriginDialog.blit(graphics, card.icon(), bounds.x() + (CARD_WIDTH - 32) / 2, bounds.y() + 9, 32, 32,
                    0, 0, 32, 32, 32, 32, 0xffffff, 1);
            graphics.drawCenteredString(client.font, Component.translatable(card.nameKey()),
                    bounds.x() + CARD_WIDTH / 2, bounds.y() + 49, 0xfff3f3f6);
        }
        graphics.disableScissor();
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
            if (layout.close().contains(x, y)) closeDialog();
            else if (layout.start().contains(x, y) && !holding && send(OriginNetwork.Action.BEGIN, dialog.card())) {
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
        dialog = new OriginDialog(card);
        hasArtwork = minecraft.getResourceManager().getResource(dialog.artwork()).isPresent();
        closingDialog = false;
        dialogChangedAt = now;
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !holding) return false;
        cancelHold();
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || !holding) return false;
        if (!dialogLayout(System.nanoTime()).start().contains(x, y)) cancelHold();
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
        if (holding && dialog != null) send(OriginNetwork.Action.CANCEL, dialog.card());
        holding = false;
        holdStarted = 0;
    }

    private float holdProgress(long now) {
        return holdStarted == 0 ? 0 : Mth.clamp((float) (now - holdStarted) / HOLD_NANOS, 0, 1);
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
            if (cardBounds(width, height, cards.size(), i).contains(x, y)) return cards.get(i);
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
