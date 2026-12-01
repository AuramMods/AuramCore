package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import art.arcane.auram.join.RecipeReloadNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiStartWork {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long FRAME_BUDGET_NANOS = 12_000_000L;
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static Job pending;
    private static Job executing;

    private JeiStartWork() {}

    public static boolean schedule(Runnable start, Runnable stop) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener connection = client.getConnection();
        if (!ENABLED || connection == null) return false;
        pending = new Job(connection, start, stop);
        return true;
    }

    public static void cancel() {
        pending = null;
    }

    public static boolean isExecuting() {
        return executing != null;
    }

    public static boolean isBatchingRecipeRegistration() {
        return executing != null && executing.batchRecipes;
    }

    public static void later(Runnable work) {
        executing.next.addLast(work);
    }

    public static void enqueueBatchedRecipeRegistration(Runnable register) {
        later(() -> {
            Job job = executing;
            job.batchRecipes = true;
            try {
                register.run();
            } finally {
                job.batchRecipes = false;
            }
        });
    }

    public static <T> void batches(List<T> source, int size, Consumer<List<T>> consumer) {
        if (source.isEmpty()) return;
        List<T> copy = new ArrayList<>(source);
        for (int i = 0; i < copy.size(); i += size) {
            List<T> batch = copy.subList(i, Math.min(i + size, copy.size()));
            later(() -> consumer.accept(batch));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending == null) return;
        Minecraft client = Minecraft.getInstance();
        Job job = pending;
        if (client.getConnection() != job.connection || !job.connection.getConnection().isConnected()) {
            cancel();
            return;
        }
        if (RecipeReloadNetwork.isReloading(job.connection.getConnection())
                || client.level == null || client.player == null || client.getOverlay() != null
                || client.screen instanceof ReceivingLevelScreen) return;
        if (!job.started) {
            ChunkPos chunk = client.player.chunkPosition();
            if (client.screen != null || !client.level.getChunkSource().hasChunk(chunk.x, chunk.z)) return;
            if (!job.sawPlayableFrame) {
                job.sawPlayableFrame = true;
                return;
            }
            job.started = true;
        }

        long deadline = System.nanoTime() + FRAME_BUDGET_NANOS;
        executing = job;
        try {
            do {
                job.queue.removeFirst().run();
                // Nested work belongs immediately after the phase that produced it, ahead of
                // the next plugin or the publication of the runtime.
                while (!job.next.isEmpty()) job.queue.addFirst(job.next.removeLast());
            } while (pending == job && !job.queue.isEmpty() && System.nanoTime() < deadline);
            if (pending == job && job.queue.isEmpty()) cancel();
        } catch (LinkageError | RuntimeException e) {
            LOGGER.error("Incremental JEI startup failed, retrying normal startup", e);
            cancel();
            executing = null;
            job.stop.run();
            job.start.run();
        } finally {
            executing = null;
        }
    }

    private static final class Job {
        final ClientPacketListener connection;
        final Runnable start;
        final Runnable stop;
        final Deque<Runnable> queue = new ArrayDeque<>();
        final Deque<Runnable> next = new ArrayDeque<>();
        boolean batchRecipes;
        boolean sawPlayableFrame;
        boolean started;

        Job(ClientPacketListener connection, Runnable start, Runnable stop) {
            this.connection = connection;
            this.start = start;
            this.stop = stop;
            queue.add(start);
        }
    }
}
