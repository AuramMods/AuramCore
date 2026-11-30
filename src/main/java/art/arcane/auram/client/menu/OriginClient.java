package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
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

    private OriginClient() {}

    static OriginNetwork.State state() {
        return state;
    }

    @Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            OriginNetwork.setReceiver(OriginClient::receive);
        }
    }

    private static void receive(OriginNetwork.State received) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) OriginNetwork.applySelection(client.player, received);
        state = received;
        verifyAt = 0;
        if (panel != null) panel.stateChanged(received);
        if (client.screen instanceof OriginScreen && received.status() == OriginNetwork.Status.PREPARING
                && received.choices().isEmpty()) client.setScreen(null);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void restrictScreens(ScreenEvent.Opening event) {
        if (!ZeroDimension.contains(Minecraft.getInstance().level)) return;
        var screen = event.getNewScreen();
        if (screen instanceof ChatScreen || screen instanceof InventoryScreen
                || screen instanceof CreativeModeInventoryScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideManaInZero(RenderGuiOverlayEvent.Pre event) {
        if (ARS_MANA.equals(event.getOverlay().id()) && ZeroDimension.contains(Minecraft.getInstance().level)) {
            event.setCanceled(true);
        }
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

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        if (!ZeroDimension.contains(client.level)) {
            panel = null;
            world = null;
            verifyAt = 0;
            if (client.screen instanceof OriginScreen) client.setScreen(null);
            return;
        }

        if (client.player == null || client.getOverlay() != null) return;
        if (world != client.level) {
            world = client.level;
            panel = new OriginScreen();
            verifyAt = 0;
        }
        long now = System.nanoTime();
        if (verifyAt != 0 && now - verifyAt < 0) return;
        verifyAt = now + VERIFY_NANOS;
        if (client.screen == null) resumePicker(client);
    }

    static boolean resumePicker(Minecraft client) {
        if (panel == null || world != client.level || client.player == null || client.getOverlay() != null
                || state == null || state.selected() != null || state.choices().isEmpty()) return false;
        client.setScreen(panel);
        return client.screen == panel;
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        state = null;
        panel = null;
        world = null;
        verifyAt = 0;
    }
}
