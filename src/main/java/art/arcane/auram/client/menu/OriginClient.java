package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class OriginClient {
    private static final ResourceLocation ARS_MANA = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "mana_hud");
    private static final long VERIFY_NANOS = TimeUnit.SECONDS.toNanos(1);
    private static OriginNetwork.State state;
    private static OriginScreen panel;
    private static ClientLevel world;
    private static long verifyAt;
    private static long requestAt;

    private OriginClient() {}

    static OriginNetwork.State state() {
        return state;
    }

    private static boolean shouldShowPicker() {
        return state == null || state.selected() == null
                && (state.status() != OriginNetwork.Status.PREPARING || !state.choices().isEmpty());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void restrictScreens(ScreenEvent.Opening event) {
        if (!ZeroDimension.contains(Minecraft.getInstance().level)) return;
        var screen = event.getNewScreen();
        if (screen instanceof ChatScreen || screen instanceof InventoryScreen
                || screen instanceof CreativeModeInventoryScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideOverlaysInZero(RenderGuiOverlayEvent.Pre event) {
        var id = event.getOverlay().id();
        if ((ARS_MANA.equals(id) || VanillaGuiOverlay.HOTBAR.id().equals(id)
                || VanillaGuiOverlay.DEBUG_TEXT.id().equals(id) || VanillaGuiOverlay.FPS_GRAPH.id().equals(id))
                && ZeroDimension.contains(Minecraft.getInstance().level)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fixCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!ZeroDimension.contains(Minecraft.getInstance().level)) return;
        event.setYaw(ZeroDimension.START_YAW);
        event.setPitch(ZeroDimension.START_PITCH);
        event.setRoll(0);
    }

    @SubscribeEvent
    public static void screenClosing(ScreenEvent.Closing event) {
        if (ZeroDimension.contains(Minecraft.getInstance().level)) verifyAt = 0;
    }

    public static void tick(Minecraft client) {
        var listener = client.getConnection();
        if (client.player == null || listener == null) return;
        Connection connection = listener.getConnection();
        var received = OriginNetwork.clientState(connection);
        if (received != state) {
            state = received;
            verifyAt = 0;
            if (received != null) {
                OriginNetwork.applySelection(client.player, received);
                if (panel != null) panel.stateChanged(received);
            }
        }
        if (!ZeroDimension.contains(client.level)) {
            panel = null;
            world = null;
            verifyAt = 0;
            requestAt = 0;
            if (client.screen instanceof OriginScreen) client.setScreen(null);
            return;
        }

        if (world != client.level) {
            world = client.level;
            panel = new OriginScreen();
            verifyAt = 0;
            requestAt = 0;
        }
        if (!shouldShowPicker() && client.screen instanceof OriginScreen) client.setScreen(null);

        long now = System.nanoTime();
        if (verifyAt != 0 && now - verifyAt < 0) return;
        verifyAt = now + VERIFY_NANOS;
        if ((state == null || state.choices().isEmpty()) && (requestAt == 0 || now - requestAt >= 0)) {
            requestAt = now + VERIFY_NANOS;
            requestState(client, connection);
        }
        if (client.screen == null) resumePicker(client);
    }

    private static void requestState(Minecraft client, Connection connection) {
        var server = client.getSingleplayerServer();
        if (server == null || !connection.isMemoryConnection()) {
            OriginNetwork.requestState(connection);
            return;
        }
        // A newly created integrated world may have sent its first packet before the client entered play.
        var id = client.player.getUUID();
        var expected = state;
        server.execute(() -> {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null && ZeroDimension.contains(player.level())) {
                OriginNetwork.supplyLocalState(connection, expected, OriginNetwork.snapshot(player));
            }
        });
    }

    public static boolean resumePicker(Minecraft client) {
        if (panel == null || world != client.level || client.player == null || client.getOverlay() != null
                || !shouldShowPicker()) return false;
        client.setScreen(panel);
        return client.screen == panel;
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        state = null;
        panel = null;
        world = null;
        verifyAt = 0;
        requestAt = 0;
    }
}
