package art.arcane.auram.client.menu;

import art.arcane.auram.mixin.menu.FtbScreenFocusAccess;
import dev.ftb.mods.ftblibrary.ui.BaseScreen;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import dev.ftb.mods.ftblibrary.ui.ScreenWrapper;
import dev.ftb.mods.ftblibrary.ui.TextBox;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.client.gui.MyTeamScreen;
import dev.ftb.mods.ftbteams.net.OpenGUIMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;

public final class FtbSocialMenu {
    private static final String TEAMS_GUI = "dev.ftb.mods.ftbteams.client.gui.";
    private static final String CONFIG_GUI = "dev.ftb.mods.ftblibrary.config.ui.";
    private static final long OPEN_TIMEOUT_NANOS = 8_000_000_000L;
    private static PendingOpen pending;

    private FtbSocialMenu() {}

    static void disconnect() {
        pending = null;
    }

    static boolean available() {
        return FTBTeamsAPI.api().isClientManagerLoaded();
    }

    static void open(Minecraft client) {
        var connection = client.getConnection();
        if (connection == null) return;

        long now = System.nanoTime();
        boolean needsRequest = pending == null || pending.connection() != connection || pending.loading().expired(now);
        var loading = new Loading(needsRequest ? now + OPEN_TIMEOUT_NANOS : pending.loading().expiresAt);
        client.setScreen(loading);
        if (client.screen != loading) return;

        pending = new PendingOpen(connection, loading);
        if (needsRequest) new OpenGUIMessage().sendToServer();
    }

    static boolean ignoreDelayedOpen(Minecraft client, Screen next) {
        if (!(next instanceof ScreenWrapper wrapper && wrapper.getGui() instanceof MyTeamScreen) || pending == null) {
            return false;
        }
        var request = pending;
        pending = null;
        return request.connection() == client.getConnection() && client.screen != request.loading();
    }

    static boolean canRetry(Screen screen) {
        return screen instanceof Loading loading && loading.expired(System.nanoTime());
    }

    static boolean matches(Screen screen) {
        return screen instanceof ScreenWrapper wrapper && root(wrapper.getGui()) != null;
    }

    static boolean hasDialog(Screen screen) {
        return screen instanceof ScreenWrapper wrapper && !(wrapper.getGui() instanceof MyTeamScreen)
                && root(wrapper.getGui()) != null;
    }

    static boolean editingText(Screen screen) {
        return screen instanceof ScreenWrapper wrapper
                && ((FtbScreenFocusAccess) (Object) wrapper.getGui()).auram$getFocusedWidget() instanceof TextBox box
                && box.isFocused();
    }

    public static MyTeamScreen root(BaseScreen gui) {
        while (!(gui instanceof MyTeamScreen)) {
            String type = gui.getClass().getName();
            if ((!type.startsWith(TEAMS_GUI) && !type.startsWith(CONFIG_GUI))
                    || !(gui.getPrevScreen() instanceof ScreenWrapper previous)) return null;
            gui = previous.getGui();
        }
        return (MyTeamScreen) gui;
    }

    static void drawUnderDialog(Screen screen, GuiGraphics graphics, float partialTick) {
        if (!(screen instanceof ScreenWrapper wrapper) || wrapper.getGui() instanceof MyTeamScreen) return;
        var page = root(wrapper.getGui());
        if (page == null) return;
        if (page.width != screen.width || page.height != screen.height - AuramMenu.BAR_HEIGHT) page.initGui();

        // FTB continues to own input, focus and the Back action on the current dialog.
        page.updateGui(-1, -1, partialTick);
        GuiHelper.setupDrawing();
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, -200);
        var theme = page.getTheme();
        page.draw(graphics, theme, page.getX(), page.getY(), page.width, page.height);
        page.drawForeground(graphics, theme, page.getX(), page.getY(), page.width, page.height);
        graphics.flush();
        pose.translate(0, 0, 100);
        graphics.fill(0, AuramMenu.BAR_HEIGHT, screen.width, screen.height, 0x89040710);
        graphics.flush();
        pose.popPose();
    }

    static final class Loading extends Screen {
        private final long expiresAt;

        private Loading(long expiresAt) {
            super(Component.translatable("gui.auram.menu.social"));
            this.expiresAt = expiresAt;
        }

        private boolean expired(long now) {
            return now - expiresAt >= 0;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            var status = expired(System.nanoTime()) ? "gui.auram.menu.social_timeout" : "gui.auram.menu.opening_social";
            graphics.drawCenteredString(font, Component.translatable(status),
                    width / 2, (height + AuramMenu.BAR_HEIGHT) / 2, 0xffcbdce5);
        }
    }

    private record PendingOpen(ClientPacketListener connection, Loading loading) {}
}
