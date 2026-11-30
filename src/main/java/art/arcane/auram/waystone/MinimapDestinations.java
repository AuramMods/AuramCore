package art.arcane.auram.waystone;

import art.arcane.auram.Auram;
import art.arcane.auram.map.DimensionMapPolicy;
import dev.ftb.mods.ftbchunks.client.FTBChunksClientConfig;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class MinimapDestinations {
    private static final KeyMapping CURSOR = new KeyMapping("key.auram.minimap_cursor",
            GLFW.GLFW_KEY_RIGHT_ALT, "key.categories.auram");
    private static final long MAX_FRAME_AGE = TimeUnit.MILLISECONDS.toNanos(200);
    private static final List<Hit> HITS = new ArrayList<>();
    private static boolean active;
    private static long frame;

    private MinimapDestinations() {}

    @Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Keys {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            if (ModList.get().isLoaded("ftbchunks")) event.register(CURSOR);
        }
    }

    @SubscribeEvent
    public static void key(InputEvent.Key event) {
        if (!ModList.get().isLoaded("ftbchunks") || !CURSOR.matches(event.getKey(), event.getScanCode())) return;
        var client = Minecraft.getInstance();
        if (event.getAction() == GLFW.GLFW_RELEASE) {
            finish(client);
        } else if (event.getAction() == GLFW.GLFW_PRESS && available(client) && client.mouseHandler.isMouseGrabbed()) {
            active = true;
            client.mouseHandler.releaseMouse();
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (active && event.phase == TickEvent.Phase.END) {
            var client = Minecraft.getInstance();
            if (!available(client) || !CURSOR.isDown() || client.mouseHandler.isMouseGrabbed()) finish(client);
        }
    }

    @SubscribeEvent
    public static void click(InputEvent.MouseButton.Pre event) {
        if (!active) return;
        var client = Minecraft.getInstance();
        if (!available(client)) {
            finish(client);
            return;
        }
        event.setCanceled(true);
        if (event.getAction() != GLFW.GLFW_PRESS || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT
                || System.nanoTime() - frame > MAX_FRAME_AGE) return;
        var window = client.getWindow();
        double x = client.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
        double y = client.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
        for (int i = HITS.size() - 1; i >= 0; i--) {
            var hit = HITS.get(i);
            if (hit.contains(x, y)) {
                var marker = hit.marker();
                // FTB Essentials reads the destination as a greedy string, including spaces.
                client.player.connection.sendCommand((marker.warp() ? "warp " : "home ") + marker.destination().name());
                return;
            }
        }
    }

    private static boolean available(Minecraft client) {
        return client.screen == null && client.player != null && client.isWindowActive() && !client.options.hideGui
                && !DimensionMapPolicy.blocked(client.level) && FTBChunksClientConfig.MINIMAP_ENABLED.get()
                && FTBChunksClientConfig.MINIMAP_VISIBILITY.get() != 0 && FTBChunksClientConfig.MINIMAP_WAYPOINTS.get();
    }

    private static void finish(Minecraft client) {
        if (!active) return;
        active = false;
        HITS.clear();
        if (client.screen == null && client.player != null && client.isWindowActive()) client.mouseHandler.grabMouse();
    }

    public static void beginFrame() {
        if (!active) return;
        frame = System.nanoTime();
        HITS.clear();
    }

    static void record(DestinationMapNetwork.Marker marker, GuiGraphics graphics, int x, int y, int width, int height) {
        if (!active) return;
        var pose = graphics.pose().last().pose();
        var topLeft = pose.transformPosition(x, y, 0, new Vector3f());
        var bottomRight = pose.transformPosition(x + width, y + height, 0, new Vector3f());
        HITS.add(new Hit(marker, topLeft.x, topLeft.y, bottomRight.x, bottomRight.y));
    }

    private record Hit(DestinationMapNetwork.Marker marker, float left, float top, float right, float bottom) {
        boolean contains(double x, double y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }
}
