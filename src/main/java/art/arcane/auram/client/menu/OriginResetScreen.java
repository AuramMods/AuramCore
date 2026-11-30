package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginReset;
import art.arcane.auram.origin.OriginResetNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

final class OriginResetScreen extends Screen {
    private static final int ACCENT = 0xffffa290;
    private static final long HOLD_NANOS = TimeUnit.MILLISECONDS.toNanos(OriginReset.HOLD_MILLIS);
    private final UUID token;
    private final Screen previous;
    private final Component description;
    private final boolean failed;
    private final long expires = System.nanoTime() + TimeUnit.MINUTES.toNanos(2);
    private OriginDialog.Bounds resetButton;
    private boolean holding;
    private boolean finished;
    private long holdStart;

    private OriginResetScreen(OriginResetNetwork.Prompt prompt, Screen previous) {
        super(Component.translatable(prompt.status() == OriginResetNetwork.Status.FAILED
                ? "gui.auram.origin.reset.failed" : "gui.auram.origin.reset.title"));
        token = prompt.token();
        this.previous = previous;
        failed = prompt.status() == OriginResetNetwork.Status.FAILED;
        description = failed ? Component.translatable("gui.auram.origin.reset.failed_detail")
                : Component.translatable("gui.auram.origin.reset.details", prompt.requester());
    }

    @Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            OriginResetNetwork.setReceiver(OriginResetScreen::receive);
        }
    }

    private static void receive(OriginResetNetwork.Prompt prompt) {
        var client = Minecraft.getInstance();
        OriginResetScreen active = client.screen instanceof OriginResetScreen screen ? screen : null;
        switch (prompt.status()) {
            case OFFER, FAILED -> {
                Screen previous = active == null ? client.screen : active.previous;
                if (active != null) active.finished = true;
                client.setScreen(new OriginResetScreen(prompt, previous));
            }
            case COMPLETED -> {
                if (active != null) active.finished = true;
                client.setScreen(null);
            }
            case HOLDING -> {
                if (active != null && active.token.equals(prompt.token()) && active.holding && active.holdStart == 0) {
                    active.holdStart = System.nanoTime();
                }
            }
            case CLOSED -> {
                if (active != null && active.token.equals(prompt.token())) {
                    active.finished = true;
                    client.setScreen(null);
                }
            }
        }
    }

    @Override
    protected void init() {
        int contentWidth = Math.min(310, width - 24);
        int x = (width - contentWidth) / 2;
        int y = centerY() + 27;
        int controlWidth = Math.min(126, (contentWidth - 28) / 2);
        resetButton = new OriginDialog.Bounds(x + contentWidth - 12 - controlWidth, y, controlWidth, 24);
        addRenderableWidget(Button.builder(Component.translatable(failed ? "gui.done" : "gui.cancel"), widget -> onClose())
                .bounds(x + 12, y, controlWidth, 24).build());
    }

    @Override
    public void tick() {
        if (!failed && !finished && System.nanoTime() - expires >= 0) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (finished) return;
        if (!failed) send(OriginResetNetwork.Action.DECLINE);
        finished = true;
        minecraft.setScreen(previous);
    }

    @Override
    public void removed() {
        if (!finished && !failed) send(OriginResetNetwork.Action.DECLINE);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!failed && !finished && !holding && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && resetButton.contains(x, y)) {
            holding = true;
            holdStart = 0;
            send(OriginResetNetwork.Action.BEGIN);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (holding && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            release();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (holding && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (!resetButton.contains(x, y)) release();
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        if (holding && (!minecraft.isWindowActive() || !resetButton.contains(mouseX, mouseY)
                || GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS)) {
            release();
        }
        float progress = holdStart == 0 ? 0 : Mth.clamp((float) (System.nanoTime() - holdStart) / HOLD_NANOS, 0, 1);
        if (holding && progress >= 1) {
            holding = false;
            finished = true;
            send(OriginResetNetwork.Action.CONFIRM);
        }

        int w = Math.min(310, width - 24);
        int x = (width - w) / 2;
        int y = centerY() - 59;
        graphics.fill(0, 0, width, height, 0x9a080a13);
        graphics.fill(x - 3, y + 4, x + w + 3, y + 117, 0x99000000);
        graphics.fillGradient(x, y, x + w, y + 114, 0xff2c202b, 0xff111521);
        graphics.renderOutline(x, y, w, 114, 0xb1ae6462);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, ACCENT);
        graphics.drawString(font, title, x + 12, y + 14, 0xffffe4df);
        graphics.drawWordWrap(font, description, x + 12, y + 31, w - 24, 0xffe4d8de);

        if (!failed) {
            var bounds = resetButton;
            graphics.fillGradient(bounds.x(), bounds.y(), bounds.right(), bounds.bottom(),
                    bounds.contains(mouseX, mouseY) ? 0xff64312e : 0xff45252c, 0xff291b27);
            if (progress > 0) {
                int end = bounds.x() + 1 + Math.round((bounds.width() - 2) * progress);
                graphics.fill(bounds.x() + 1, bounds.y() + 1, end, bounds.bottom() - 1, 0xff93483c);
                graphics.fill(bounds.x() + 1, bounds.bottom() - 3, end, bounds.bottom() - 1, ACCENT);
            }
            graphics.renderOutline(bounds.x(), bounds.y(), bounds.width(), bounds.height(), ACCENT);
            graphics.drawCenteredString(font, Component.translatable("gui.auram.origin.reset.hold"),
                    bounds.x() + bounds.width() / 2, bounds.y() + 8, 0xfffff4f1);
        }
        super.render(graphics, mouseX, mouseY, tick);
    }

    private int centerY() {
        return Math.max(62, height / 2);
    }

    private void release() {
        holding = false;
        holdStart = 0;
        send(OriginResetNetwork.Action.RELEASE);
    }

    private void send(OriginResetNetwork.Action action) {
        var connection = minecraft.getConnection();
        if (connection != null) OriginResetNetwork.respond(connection.getConnection(), token, action);
    }
}
