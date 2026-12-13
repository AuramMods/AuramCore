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

import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiStartWork {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long MIN_FRAME_BUDGET_NANOS = 1_000_000L;
    private static final long MAX_FRAME_BUDGET_NANOS = 2_000_000L;
    private static final long SIXTY_FPS_FRAME_NANOS = 1_000_000_000L / 60;
    private static final boolean TRACE = Boolean.getBoolean("auram.join.traceJeiWork");
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static WeakReference<ClientPacketListener> boostedJoin = new WeakReference<>(null);
    private static Job pending;
    private static Job executing;

    private JeiStartWork() {}

    public static boolean schedule(Runnable start, Runnable stop) {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener connection = client.getConnection();
        if (!ENABLED || connection == null) return false;
        pending = new Job(connection, start, stop, client.screen instanceof ReceivingLevelScreen);
        return true;
    }

    public static void cancel() {
        pending = null;
    }

    static boolean canRequestFastMode() {
        return pending != null && !pending.fastRequested;
    }

    static void requestFastMode() {
        if (pending != null) pending.fastRequested = true;
    }

    static boolean hasPendingStartup() { return pending != null; }

    public static boolean isExecuting() {
        return executing != null;
    }

    public static boolean isBatchingRecipeRegistration() {
        return executing != null && executing.batchRecipes;
    }

    public static void later(Runnable work) {
        executing.next.addLast(work);
    }

    public static void beforeRuntimePublication(Runnable work) {
        executing.beforePublication.addLast(work);
    }

    public static void publishRuntime() {
        executing.beforePublication.forEach(Runnable::run);
        executing.beforePublication.clear();
    }

    private static boolean hasTime() {
        Job job = executing;
        return pending == job && job.budget.canContinue(System.nanoTime(), job.fastRequested, JeiStartWork::idle);
    }

    private static boolean idle() {
        return !Minecraft.getInstance().isWindowActive() || JeiDynamicFps.isIdle();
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

    public static <T> void batches(List<T> source, int maxSize, Consumer<List<T>> consumer) {
        if (source.isEmpty()) return;
        List<T> recipes = new ArrayList<>(source);
        later(new Runnable() {
            private int offset;
            private int batchSize = 1;

            @Override
            public void run() {
                int end = Math.min(offset + batchSize, recipes.size());
                long start = System.nanoTime();
                consumer.accept(recipes.subList(offset, end));
                long duration = System.nanoTime() - start;
                if (duration > MIN_FRAME_BUDGET_NANOS) {
                    batchSize = Math.max(1, batchSize / 2);
                } else if (duration < MIN_FRAME_BUDGET_NANOS / 3) {
                    batchSize = Math.min(maxSize, batchSize * 2);
                }
                offset = end;
                if (offset < recipes.size()) executing.queue.addFirst(this);
            }
        });
    }

    public static <T> void forEach(Iterator<T> items, Consumer<T> consume) {
        repeat(() -> {
            if (!items.hasNext()) return true;
            consume.accept(items.next());
            return false;
        });
    }

    public static void repeat(BooleanSupplier step) {
        later(new Runnable() {
            @Override
            public void run() {
                do {
                    if (step.getAsBoolean()) return;
                } while (hasTime());
                executing.queue.addFirst(this);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterFrame(TickEvent.RenderTickEvent event) {
        Job job = pending;
        if (job == null) return;
        if (event.phase == TickEvent.Phase.START) {
            job.frameStart = System.nanoTime();
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() != job.connection || !job.connection.getConnection().isConnected()) {
            cancel();
            return;
        }
        boolean receiving = client.screen instanceof ReceivingLevelScreen;
        boolean joining = !job.started && (receiving || job.joinCandidate)
                && boostedJoin.get() != job.connection;
        if (!receiving) job.joinCandidate = false;
        if (RecipeReloadNetwork.isReloading(job.connection.getConnection())
                || client.level == null || client.player == null || client.getOverlay() != null
                || (receiving && !joining)) return;
        if (!job.started) {
            ChunkPos chunk = client.player.chunkPosition();
            if (!client.level.getChunkSource().hasChunk(chunk.x, chunk.z)) return;
            if (!joining && !job.fastRequested && !idle() && !job.sawPlayableFrame) {
                job.sawPlayableFrame = true;
                return;
            }
            if (joining) {
                boostedJoin = new WeakReference<>(job.connection);
                if (TRACE) LOGGER.info("JEI starting with a 10-second world join budget");
            }
            job.started = true;
        }

        long now = System.nanoTime();
        long renderTime = now - job.frameStart;
        if (job.averageRenderTime == 0) job.averageRenderTime = renderTime;
        // A consistently slower renderer still gets up to two milliseconds.
        // A frame that overruns its recent rendering time uses the smaller slice.
        long targetFrameTime = Math.max(SIXTY_FPS_FRAME_NANOS, job.averageRenderTime + MAX_FRAME_BUDGET_NANOS);
        long headroom = targetFrameTime - renderTime;
        job.averageRenderTime += (renderTime - job.averageRenderTime) / 16;
        long budget = Math.max(MIN_FRAME_BUDGET_NANOS, Math.min(MAX_FRAME_BUDGET_NANOS, headroom));
        job.budget = new JeiWorkBudget(now, budget, joining);
        executing = job;
        try {
            do {
                Runnable work = job.queue.removeFirst();
                if (TRACE) runTimed(work);
                else work.run();
                // Nested work belongs immediately after the phase that produced it, ahead of
                // the next plugin or the publication of the runtime.
                while (!job.next.isEmpty()) job.queue.addFirst(job.next.removeLast());
            } while (!job.queue.isEmpty() && hasTime());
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

    private static void runTimed(Runnable work) {
        long start = System.nanoTime();
        work.run();
        long elapsed = System.nanoTime() - start;
        if (elapsed > 10_000_000L) {
            LOGGER.info("JEI render task took {} ms ({})", elapsed / 1_000_000.0, work.getClass().getName());
        }
    }

    private static final class Job {
        final ClientPacketListener connection;
        final Runnable start;
        final Runnable stop;
        final Deque<Runnable> queue = new ArrayDeque<>();
        final Deque<Runnable> next = new ArrayDeque<>();
        final Deque<Runnable> beforePublication = new ArrayDeque<>();
        long frameStart;
        long averageRenderTime;
        JeiWorkBudget budget;
        boolean batchRecipes;
        boolean sawPlayableFrame;
        boolean started;
        boolean joinCandidate;
        boolean fastRequested;

        Job(ClientPacketListener connection, Runnable start, Runnable stop, boolean joinCandidate) {
            this.connection = connection;
            this.start = start;
            this.stop = stop;
            this.joinCandidate = joinCandidate;
            queue.add(start);
        }
    }
}
