package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.OriginStart;
import com.mojang.blaze3d.systems.RenderSystem;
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
    private static final ResourceLocation LOGO = new ResourceLocation(Auram.MODID, "textures/gui/origins/wordmark.png");
    private static final ResourceLocation GLOW = new ResourceLocation(Auram.MODID, "textures/gui/origins/glow.png");
    private static final Component SUBTITLE = Component.translatable("gui.auram.origin.new_beginning");
    private static final Component HOLD = Component.translatable("gui.auram.origin.hold");
    private static final Component PREPARING = Component.translatable("gui.auram.origin.preparing");
    private static final Component TRY_AGAIN = Component.translatable("gui.auram.origin.try_again");
    private static final Component LOOK = Component.translatable("gui.auram.origin.look");
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(OriginStart.HOLD_MILLIS);
    private static final int CARD_WIDTH = 114;
    private static final int CARD_HEIGHT = 76;
    private static final int CARD_GAP = 12;

    private final MenuGlass glass = new MenuGlass();
    private OriginNetwork.Card held;
    private long holdStarted;
    private boolean submitted;
    private boolean looking;
    private int rowOffset;

    OriginScreen() {
        super(Component.literal("Auram"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(new PauseScreen(true));
    }

    @Override
    public void removed() {
        cancelHold();
        looking = false;
        glass.close();
    }

    void stateChanged(OriginNetwork.State state) {
        if (state.status() == OriginNetwork.Status.HOLDING && held != null && !submitted && holdStarted == 0) {
            holdStarted = System.nanoTime();
        } else if (state.status() == OriginNetwork.Status.TRY_AGAIN || state.selected() != null) {
            held = null;
            holdStarted = 0;
            submitted = false;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (held != null && !submitted && (GLFW.glfwGetMouseButton(
                minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS
                || !held.equals(cardAt(mouseX, mouseY)))) cancelHold();

        if (held != null && !submitted && progress() >= 1 && send(OriginNetwork.Action.CONFIRM, held)) submitted = true;
        drawOriginScene(graphics, width, height, mouseX, mouseY, false);
    }

    void drawOriginScene(GuiGraphics graphics, int w, int h, int mouseX, int mouseY, boolean underMenu) {
        Minecraft client = Minecraft.getInstance();
        glass.drawWhole(client, graphics, w, h);
        graphics.fillGradient(0, 0, w, h, 0x700b041a, 0xd2050613);
        int logoWidth = Math.min(208, w - 20);
        int logoHeight = Math.max(1, Math.round(logoWidth * 395F / 1920));
        int logoY = Math.max(8, Math.min(h / 4 - logoHeight, h / 7));
        graphics.blit(LOGO, (w - logoWidth) / 2, logoY, logoWidth, logoHeight, 0, 0, 1920, 395, 1920, 395);
        graphics.drawCenteredString(client.font, SUBTITLE, w / 2, logoY + logoHeight + 10, 0xffdfcce9);

        int cardTop = cardTop(h);
        List<OriginNetwork.Card> cards = cards();
        graphics.enableScissor(0, cardTop - 12, w, Math.max(cardTop - 12, h - 24));
        for (int index = rowOffset * columns(w); index < cards.size(); index++) {
            OriginNetwork.Card card = cards.get(index);
            int x = cardX(w, cards.size(), index);
            int y = cardY(w, h, index);
            if (y >= h - 24) break;
            boolean hover = contains(x, y, mouseX, mouseY);
            float fill = card.equals(held) ? (submitted ? 1 : progress()) : 0;
            if (hover || fill > 0) glow(graphics, x, y, card.color(), 0.36F + 0.58F * fill);
            int edge = (hover || fill > 0 ? 0xe0 : 0x66) << 24 | card.color() & 0xffffff;
            graphics.fill(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, edge);
            graphics.fillGradient(x + 1, y + 1, x + CARD_WIDTH - 1, y + CARD_HEIGHT - 1,
                    0xf41c2534, 0xfb0d1020);
            graphics.blit(card.icon(), x + (CARD_WIDTH - 32) / 2, y + 9, 32, 32, 0, 0, 32, 32, 32, 32);
            graphics.drawCenteredString(client.font, Component.translatable(card.nameKey()),
                    x + CARD_WIDTH / 2, y + 47, 0xfff3f3f6);
            if (fill > 0) graphics.fill(x + 2, y + CARD_HEIGHT - 3,
                    x + 2 + Math.round((CARD_WIDTH - 4) * fill), y + CARD_HEIGHT - 1, 0xff000000 | card.color());
            else if (hover) graphics.drawCenteredString(client.font, HOLD, x + CARD_WIDTH / 2, y + 61, 0xffbdb9c9);
        }
        graphics.disableScissor();
        if (!underMenu) {
            OriginNetwork.State state = OriginClient.state();
            Component footer = submitted || state != null && state.status() == OriginNetwork.Status.PREPARING ? PREPARING
                    : state != null && state.status() == OriginNetwork.Status.TRY_AGAIN ? TRY_AGAIN : LOOK;
            graphics.drawCenteredString(client.font, footer, w / 2, h - 16, 0xffbdb9c9);
        } else {
            graphics.fill(0, 0, w, h, 0x9a090715);
        }
    }

    private static void glow(GuiGraphics graphics, int x, int y, int rgb, float strength) {
        graphics.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.setColor((rgb >>> 16 & 255) / 255F, (rgb >>> 8 & 255) / 255F, (rgb & 255) / 255F, strength);
        graphics.blit(GLOW, x - 46, y - 38, CARD_WIDTH + 92, CARD_HEIGHT + 76, 0, 0, 128, 128, 128, 128);
        graphics.flush();
        graphics.setColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            looking = true;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || submitted) return false;
        OriginNetwork.State state = OriginClient.state();
        if (state == null || state.status() == OriginNetwork.Status.PREPARING) return false;
        OriginNetwork.Card card = cardAt(x, y);
        if (card == null || !send(OriginNetwork.Action.BEGIN, card)) return false;
        held = card;
        holdStarted = 0;
        return true;
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && looking && minecraft.player != null) {
            double sensitivity = minecraft.options.sensitivity().get() * 0.6 + 0.2;
            double factor = sensitivity * sensitivity * sensitivity * 8.0 * minecraft.getWindow().getGuiScale();
            minecraft.player.turn(dx * factor, dy * factor * (minecraft.options.invertYMouse().get() ? -1 : 1));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) looking = false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !submitted) cancelHold();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        int columns = columns(width);
        int rows = (cards().size() + columns - 1) / columns;
        int fit = Math.max(1, (height - 24 - cardTop(height) + CARD_GAP) / (CARD_HEIGHT + CARD_GAP));
        rowOffset = Mth.clamp(rowOffset - (int) Math.signum(amount), 0, Math.max(0, rows - fit));
        return true;
    }

    private void cancelHold() {
        if (held != null && !submitted) send(OriginNetwork.Action.CANCEL, held);
        held = null;
        holdStarted = 0;
        submitted = false;
    }

    private float progress() {
        return holdStarted == 0 ? 0 : Mth.clamp((float) (System.nanoTime() - holdStarted) / HOLD_NANOS, 0, 1);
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
        if (y < cardTop(height) || y >= height - 24) return null;
        for (int i = rowOffset * columns(width); i < cards.size(); i++) {
            if (contains(cardX(width, cards.size(), i), cardY(width, height, i), x, y)) return cards.get(i);
        }
        return null;
    }

    private static int columns(int width) {
        return Math.max(1, (width - 24 + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
    }

    private static int cardTop(int height) {
        return Math.max(68, height / 2 - 16);
    }

    private static int cardX(int width, int size, int index) {
        int columns = columns(width);
        int inRow = Math.min(columns, size - index / columns * columns);
        return (width - (inRow * CARD_WIDTH + (inRow - 1) * CARD_GAP)) / 2 + index % columns * (CARD_WIDTH + CARD_GAP);
    }

    private int cardY(int width, int height, int index) {
        return cardTop(height) + (index / columns(width) - rowOffset) * (CARD_HEIGHT + CARD_GAP);
    }

    private static boolean contains(int x, int y, double px, double py) {
        return px >= x && px < x + CARD_WIDTH && py >= y && py < y + CARD_HEIGHT;
    }
}
