package art.arcane.auram.client.menu;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.OriginNetwork;
import art.arcane.auram.origin.ZeroDimension;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class OriginClient {
    private static OriginNetwork.State state;
    private static OriginScreen panel;
    private static ClientLevel world;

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
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft client = Minecraft.getInstance();
        if (!ZeroDimension.contains(client.level)) {
            panel = null;
            world = null;
            if (client.screen instanceof OriginScreen) client.setScreen(null);
            return;
        }

        if (client.player == null || client.getOverlay() != null) return;
        if (world != client.level) {
            world = client.level;
            panel = new OriginScreen();
        }
        if (client.screen == null && state != null && state.selected() == null && !state.choices().isEmpty()) {
            client.setScreen(panel);
        }
    }

    static void drawUnderMenu(GuiGraphics graphics, int width, int height) {
        if (panel != null) panel.drawOriginScene(graphics, width, height, Integer.MIN_VALUE, Integer.MIN_VALUE, true);
    }

    @SubscribeEvent
    public static void disconnected(ClientPlayerNetworkEvent.LoggingOut event) {
        state = null;
        panel = null;
        world = null;
    }
}
