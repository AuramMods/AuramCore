package art.arcane.auram.client.launch;

import art.arcane.auram.Auram;
import com.mojang.realmsclient.gui.screens.RealmsGenericErrorScreen;
import com.mojang.realmsclient.gui.screens.RealmsLongRunningMcoTaskScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.AlertScreen;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.DatapackLoadFailureScreen;
import net.minecraft.client.gui.screens.GenericDirtMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.SymlinkWarningScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.Connection;
import net.minecraft.realms.DisconnectedRealmsScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.EnumSet;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import static art.arcane.auram.client.launch.ProgressSampler.Workload.SERVER_JOIN;
import static art.arcane.auram.client.launch.ProgressSampler.Workload.WORLD_CREATE;
import static art.arcane.auram.client.launch.ProgressSampler.Workload.WORLD_LOAD;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class ClientLoadingProgress {
    public enum Phase {
        STARTING_INTEGRATED_SERVER, GENERATING_TERRAIN, CONNECTED, ENCRYPTING, LOGIN_ACCEPTED,
        PLAYER_LOGIN, RECEIVING_TERRAIN
    }

    private static final ArrayDeque<Attempt> PENDING = new ArrayDeque<>();
    private static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor(task -> {
        var thread = new Thread(task, "Auram loading progress");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile Attempt current;
    private static LaunchLog log;

    private ClientLoadingProgress() {}

    public static Attempt serverJoin() {
        return begin(SERVER_JOIN, false);
    }

    public static void createWorld() {
        begin(WORLD_CREATE, true);
    }

    public static void loadWorld() {
        begin(WORLD_LOAD, true);
    }

    private static synchronized Attempt begin(ProgressSampler.Workload workload, boolean continuing) {
        if (continuing && current != null && current.workload == workload) return current;
        if (current != null) end(current, -1);
        long startedAt = System.currentTimeMillis();
        Path gameDirectory = Minecraft.getInstance().gameDirectory.toPath();
        if (log == null) {
            log = new LaunchLog(gameDirectory.resolve("logs/latest.log"), ZoneId.systemDefault(), startedAt);
        }
        Attempt attempt = new Attempt(workload, new ProgressSampler(log, gameDirectory, workload, startedAt));
        current = attempt;
        boolean idle = PENDING.isEmpty();
        PENDING.addLast(attempt);
        if (idle) WORKER.execute(ClientLoadingProgress::sample);
        return attempt;
    }

    public static Attempt current() {
        return current;
    }

    public static synchronized void abort(Attempt attempt) {
        if (attempt != null && current == attempt) end(attempt, -1);
    }

    private static void end(Attempt attempt, long endTime) {
        attempt.endedAt = endTime;
        current = null;
    }

    private static void sample() {
        Attempt attempt;
        synchronized (ClientLoadingProgress.class) {
            attempt = PENDING.getFirst();
        }
        boolean repeat = false;
        try {
            repeat = attempt.sampler.update(System.nanoTime(), () -> attempt.endedAt, false);
        } catch (RuntimeException | LinkageError e) {
            ProgressSampler.LOGGER.debug("Loading progress worker stopped for {}", attempt.workload, e);
        }
        synchronized (ClientLoadingProgress.class) {
            if (!repeat) PENDING.removeFirst();
            if (!PENDING.isEmpty()) {
                WORKER.schedule(ClientLoadingProgress::sample, repeat ? 100 : 0, TimeUnit.MILLISECONDS);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void opening(ScreenEvent.Opening event) {
        Attempt attempt = current;
        if (attempt == null) return;
        Screen next = event.getNewScreen();
        if (next instanceof ReceivingLevelScreen) {
            attempt.mark(Phase.RECEIVING_TERRAIN);
        } else if (next instanceof LevelLoadingScreen) {
            attempt.mark(Phase.GENERATING_TERRAIN);
        } else if (next instanceof TitleScreen || next instanceof JoinMultiplayerScreen
                || next instanceof CreateWorldScreen || next instanceof SelectWorldScreen
                || next instanceof DisconnectedScreen || next instanceof DisconnectedRealmsScreen
                || next instanceof RealmsGenericErrorScreen || next instanceof AlertScreen
                || next instanceof DatapackLoadFailureScreen || next instanceof SymlinkWarningScreen) {
            abort(attempt);
        }
    }

    @SubscribeEvent
    public static void loggedIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Attempt attempt = current;
        if (attempt != null) {
            attempt.playConnection = event.getConnection();
            attempt.mark(Phase.PLAYER_LOGIN);
        }
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        Attempt attempt = current;
        if (attempt != null && attempt.playConnection != null) abort(attempt);
    }

    @SubscribeEvent
    public static synchronized void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Attempt attempt = current;
        if (attempt == null || attempt.playConnection == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client.screen == null && client.getOverlay() == null && client.level != null && client.player != null
                && attempt.playConnection.isConnected() && client.getConnection() != null
                && client.getConnection().getConnection() == attempt.playConnection) {
            end(attempt, System.currentTimeMillis());
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void render(ScreenEvent.Render.Post event) {
        Screen screen = event.getScreen();
        if (current == null || Minecraft.getInstance().getOverlay() != null) return;
        if (screen instanceof ConnectScreen || screen instanceof ReceivingLevelScreen
                || screen instanceof LevelLoadingScreen || screen instanceof ProgressScreen
                || screen instanceof GenericDirtMessageScreen || screen instanceof RealmsLongRunningMcoTaskScreen) {
            draw(event.getGuiGraphics());
        }
    }

    public static void draw(GuiGraphics graphics) {
        Attempt attempt = current;
        if (attempt == null) return;
        var window = Minecraft.getInstance().getWindow();
        int bottom = window.getGuiScaledHeight();
        LaunchSplashBar.draw(graphics, window.getGuiScaledWidth(), bottom - 1, bottom, 255,
                attempt.sampler.displayed());
    }

    public static final class Attempt {
        private final ProgressSampler.Workload workload;
        private final ProgressSampler sampler;
        private final EnumSet<Phase> phases = EnumSet.noneOf(Phase.class);
        private volatile long endedAt;
        private Connection playConnection;

        private Attempt(ProgressSampler.Workload workload, ProgressSampler sampler) {
            this.workload = workload;
            this.sampler = sampler;
        }

        public synchronized void mark(Phase phase) {
            if (endedAt == 0 && phases.add(phase)) sampler.checkpoint(phase.name(), System.currentTimeMillis());
        }
    }
}
