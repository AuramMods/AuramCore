package art.arcane.auram.smoke;

import com.google.common.hash.Hashing;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.NarratorStatus;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.fml.ModList;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

public final class WorldLoadClientCapture {
    private static final WorldLoadCapture.TickSeries FRAMES = new WorldLoadCapture.TickSeries();
    private static final boolean HOLD_INVENTORY_FOR_JEI = Boolean.getBoolean("auram.smoke.holdInventoryDuringJei");
    private static int join;
    private static long joinAt;
    private static long playableAt;
    private static long previousFrame;
    private static boolean jeiStarted;
    private static boolean searchChecked;
    private static Screen sampleInventory;
    private static boolean earlyInventoryChecked;
    private static boolean movementSampled;

    private WorldLoadClientCapture() {}

    public static void begin() {
        if (WorldLoadCapture.WINDOW_NANOS <= 0) return;
        join++;
        joinAt = System.nanoTime();
        playableAt = 0;
        previousFrame = 0;
        jeiStarted = false;
        searchChecked = false;
        sampleInventory = null;
        earlyInventoryChecked = false;
        movementSampled = false;
        WorldLoadCapture.mark("client_join_begin_" + join);
    }

    public static void jeiReady() {
        if (joinAt != 0) {
            jeiStarted = true;
            WorldLoadCapture.mark("jei_started_" + join);
        }
    }

    public static void openInventoryForJeiRuntime() {
        if (!HOLD_INVENTORY_FOR_JEI || playableAt == 0 || joinAt == 0 || jeiStarted) return;
        var client = Minecraft.getInstance();
        if (client.player == null || client.screen != null) return;
        client.setScreen(new InventoryScreen(client.player));
        sampleInventory = client.screen;
        WorldLoadCapture.mark("inventory_open_for_jei_runtime_" + join);
    }

    static void sampleFirstMovement(MovementInputUpdateEvent event) {
        if (joinAt == 0 || movementSampled) return;
        var client = Minecraft.getInstance();
        if (client.player != event.getEntity() || client.level == null || client.screen != null
                || client.getOverlay() != null || !client.level.isInWorldBounds(client.player.blockPosition())) return;
        var chunk = client.player.chunkPosition();
        if (!client.level.getChunkSource().hasChunk(chunk.x, chunk.z)) return;
        event.getInput().leftImpulse = 0.25F;
        movementSampled = true;
        WorldLoadCapture.mark("first_movement_input_" + join);
    }

    static void expectJeiRebuild() {
        joinAt = System.nanoTime();
        jeiStarted = false;
        searchChecked = false;
    }

    static boolean hasVerifiedJei() throws ReflectiveOperationException {
        if (!searchChecked && jeiStarted) verifySearch();
        return searchChecked;
    }

    static long playableMillis(long start) {
        return (playableAt - start) / 1_000_000L;
    }

    static boolean awaitPlayableWindow(Minecraft client) throws ReflectiveOperationException {
        if (WorldLoadCapture.WINDOW_NANOS <= 0) return true;
        if (joinAt == 0) throw new IllegalStateException("World-load capture has no active join");
        if (client.level == null || client.player == null) return false;
        long now = System.nanoTime();
        if (playableAt == 0) {
            var chunk = new ChunkPos(client.player.blockPosition());
            if (client.screen != null || client.getOverlay() != null
                    || !client.level.getChunkSource().hasChunk(chunk.x, chunk.z)) return false;
            if (GLFW.glfwGetWindowAttrib(client.getWindow().getWindow(), GLFW.GLFW_VISIBLE) != GLFW.GLFW_FALSE
                    || client.options.getSoundSourceVolume(SoundSource.MASTER) != 0
                    || client.options.narrator().get() != NarratorStatus.OFF) {
                throw new IllegalStateException("World-load client must be hidden, muted, and have the narrator off");
            }
            playableAt = now;
            WorldLoadCapture.mark("first_playable_frame_" + join);
        }
        if (previousFrame != 0) FRAMES.add(now - playableAt, now - previousFrame);
        previousFrame = now;
        if (sampleInventory != null && (jeiStarted || !HOLD_INVENTORY_FOR_JEI)) {
            if (client.screen == sampleInventory) client.setScreen(null);
            sampleInventory = null;
        }
        if (!HOLD_INVENTORY_FOR_JEI && Boolean.getBoolean("auram.smoke.earlyInventory") && !earlyInventoryChecked) {
            earlyInventoryChecked = true;
            WorldLoadCapture.mark("first_inventory_open_begin_" + join);
            client.setScreen(new InventoryScreen(client.player));
            // A mod can substitute its own inventory screen as the screen opens.
            sampleInventory = client.screen;
            WorldLoadCapture.mark("first_inventory_open_end_" + join);
        }
        if (!searchChecked && jeiStarted) verifySearch();
        if (now - playableAt < WorldLoadCapture.WINDOW_NANOS) return false;
        if (ModList.get().isLoaded("jei") && !searchChecked) return false;
        FRAMES.save("world-load-client-frames-" + join + ".csv", "frame_ms");
        WorldLoadCapture.mark("client_capture_complete_" + join);
        joinAt = 0;
        return true;
    }

    private static void verifySearch() throws ReflectiveOperationException {
        var runtime = (IJeiRuntime) Class.forName("mezz.jei.common.Internal").getMethod("getJeiRuntime").invoke(null);
        if (runtime == null) return;
        var filter = runtime.getIngredientFilter();
        var previous = filter.getFilterText();
        try {
            WorldLoadCapture.mark("first_jei_search_begin_" + join);
            filter.setFilterText("furnace");
            int matches = filter.getFilteredItemStacks().size();
            if (matches == 0) throw new IllegalStateException("JEI did not find furnace ingredients");
            if (HOLD_INVENTORY_FOR_JEI) {
                filter.setFilterText("@tconstruct");
                var tinkers = filter.getFilteredItemStacks();
                if (tinkers.isEmpty()) throw new IllegalStateException("JEI did not find Tinkers' Construct ingredients");
                WorldLoadCapture.mark("jei_tinkers_filter_matches_" + tinkers.size());
                String entries = tinkers.stream().map(stack -> stack.save(new CompoundTag()).getAsString())
                        .sorted().collect(Collectors.joining("\n"));
                String digest = Hashing.sha256().hashString(entries, StandardCharsets.UTF_8).toString();
                WorldLoadCapture.mark("jei_tinkers_visible_stacks_" + join + "_" + digest);
            }
            JoinDataSmoke.verifyJei(runtime);
            searchChecked = true;
            WorldLoadCapture.mark("first_jei_search_end_" + join + "_matches_" + matches);
            if (Boolean.getBoolean("auram.smoke.stoneWorkParity")) StoneWorkRecipeParity.capture(runtime, join);
        } finally {
            filter.setFilterText(previous);
        }
    }
}
