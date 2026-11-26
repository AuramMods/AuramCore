package art.arcane.auram.smoke;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RecipesUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Files;
import java.nio.file.Path;

@Mod.EventBusSubscriber(modid = "auram_patch_smoke", value = Dist.CLIENT)
public final class ForgeRemoteClientSmoke {
    private static boolean done;
    private static boolean connecting;
    private static int titleTicks;
    private static int captured;
    private static long reloadRequestedAt;
    private static boolean recipesReloaded;

    private ForgeRemoteClientSmoke() {}

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || !"forge-remote".equals(System.getProperty("auram.smoke"))) return;
        Minecraft client = Minecraft.getInstance();
        if (reloadRequestedAt != 0) {
            finishReloadCapture(client);
            return;
        }
        if (done) return;
        if (!connecting && client.getOverlay() == null && client.screen instanceof TitleScreen title && ++titleTicks >= 20) {
            connecting = true;
            WorldLoadClientCapture.begin();
            String server = System.getProperty("auram.smoke.connect");
            ConnectScreen.startConnecting(title, client, ServerAddress.parseString(server),
                    new ServerData("Auram QA server", server, false), false);
        }
        if (WorldLoadCapture.WINDOW_NANOS > 0 || client.level == null || client.player == null
                || client.getSingleplayerServer() != null) return;
        done = true;
        Files.writeString(Path.of("auram-forge-remote-pass.txt"), "Joined the remote server and synchronized the player.\n");
        client.stop();
    }

    @SubscribeEvent
    public static void render(TickEvent.RenderTickEvent event) throws Exception {
        if (WorldLoadCapture.WINDOW_NANOS <= 0 || done || !connecting || event.phase != TickEvent.Phase.END
                || !"forge-remote".equals(System.getProperty("auram.smoke"))) return;
        var client = Minecraft.getInstance();
        if (!WorldLoadClientCapture.awaitPlayableWindow(client)) return;
        if (++captured == 2) {
            done = true;
            if (Boolean.getBoolean("auram.smoke.reloadAfterCaptures")) {
                reloadRequestedAt = System.nanoTime();
                Files.writeString(Path.of("auram-forge-remote-ready-for-reload.txt"), "Both timing windows completed.\n");
            } else {
                Files.writeString(Path.of("auram-forge-remote-pass.txt"), "Captured a first join and reconnect.\n");
                client.stop();
            }
        } else {
            done = true;
            client.tell(() -> {
                client.level.disconnect();
                client.clearLevel(new TitleScreen());
                connecting = false;
                titleTicks = 0;
                done = false;
            });
        }
    }

    @SubscribeEvent
    public static void recipesUpdated(RecipesUpdatedEvent event) {
        if (reloadRequestedAt != 0) recipesReloaded = true;
    }

    private static void finishReloadCapture(Minecraft client) throws Exception {
        if (System.nanoTime() - reloadRequestedAt >= java.util.concurrent.TimeUnit.SECONDS.toNanos(120)) {
            throw new IllegalStateException("The remote quest edit and recipe reload were not received");
        }
        if (!recipesReloaded || client.player == null) return;
        Class<?> questFile = Class.forName("dev.ftb.mods.ftbquests.client.ClientQuestFile");
        Object file = questFile.getField("INSTANCE").get(null);
        if (file == null || !"Auram disposable world-load QA".equals(file.getClass().getMethod("getRawTitle").invoke(file))) return;

        var runtime = WorldLoadClientCapture.jeiRuntime();
        if (runtime == null) return;
        var filter = runtime.getIngredientFilter();
        var previous = filter.getFilterText();
        try {
            filter.setFilterText("furnace");
            if (filter.getFilteredItemStacks().isEmpty()) throw new IllegalStateException("JEI search failed after remote reload");
            JeiSearchParity.capture(runtime, 3);
        } finally {
            filter.setFilterText(previous);
        }
        reloadRequestedAt = 0;
        WorldLoadCapture.mark("remote_reload_and_quest_edit_verified");
        Files.writeString(Path.of("auram-forge-remote-pass.txt"), "Captured both joins and verified the edited quest title, recipe reload, and JEI.\n");
        client.stop();
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (WorldLoadCapture.WINDOW_NANOS > 0 && connecting && !done && event.getPlayer() != null) {
            WorldLoadCapture.mark("remote_logged_out_during_capture");
        }
    }
}
