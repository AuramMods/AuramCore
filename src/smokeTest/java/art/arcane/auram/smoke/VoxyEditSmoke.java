package art.arcane.auram.smoke;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

@Mod.EventBusSubscriber(modid = "auram_patch_smoke")
public final class VoxyEditSmoke {
    private static final String MODE = System.getProperty("auram.smoke", "");
    private static final BlockPos POSITION = new BlockPos(520, 80, 520);
    private static final ChunkPos COLUMN = new ChunkPos(POSITION);
    private static final List<String> TRACE = new ArrayList<>();
    private static final ConcurrentLinkedQueue<String> COMMITS = new ConcurrentLinkedQueue<>();
    private static volatile long started;
    private static volatile int age = -1;
    private static long tickStart;
    private static int loadedTicks;
    private static boolean finished;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void start(ServerStartedEvent event) throws Exception {
        if (!MODE.startsWith("voxyedit")) return;
        MinecraftServer server = event.getServer();
        if (MODE.endsWith("restart")) {
            verify(server.overworld(), Blocks.DIAMOND_BLOCK);
            Files.writeString(Path.of("auram-" + MODE + "-pass.txt"), "Final block matches vanilla and Voxy after restart\n");
            server.halt(false);
        } else {
            server.overworld().setChunkForced(COLUMN.x, COLUMN.z, true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void begin(TickEvent.ServerTickEvent event) {
        if (started != 0 && !finished && event.phase == TickEvent.Phase.START) tickStart = System.nanoTime();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void end(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || finished || !MODE.startsWith("voxyedit") || MODE.endsWith("restart")) return;
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        var chunk = level.getChunkSource().getChunkNow(COLUMN.x, COLUMN.z);
        if (started == 0) {
            if (chunk == null || !chunk.isLightCorrect() || ++loadedTicks < 50) return;
            TRACE.add("kind,tick,elapsed_ns,value");
            started = System.nanoTime();
        }
        age++;
        if (tickStart != 0) TRACE.add("tick," + age + "," + (System.nanoTime()-started) + "," + (System.nanoTime()-tickStart));
        if (age <= 143 && age % 13 == 0) {
            Block block = (age / 13) % 2 == 0 ? Blocks.GOLD_BLOCK : Blocks.IRON_BLOCK;
            if (!level.setBlock(POSITION, block.defaultBlockState(), Block.UPDATE_ALL)) throw new AssertionError("Edit failed");
            TRACE.add("edit," + age + "," + (System.nanoTime()-started) + "," + block);
        }
        if (age == 250) verify(level, Blocks.IRON_BLOCK);
        if (age == 280) {
            if (!level.setBlock(POSITION, Blocks.DIAMOND_BLOCK.defaultBlockState(), Block.UPDATE_ALL))
                throw new AssertionError("Final edit failed");
            TRACE.add("shutdown_edit," + age + "," + (System.nanoTime()-started) + ",diamond");
            Files.writeString(Path.of("auram-" + MODE + "-pass.txt"), "Settled block matched before final edit\n");
            finished = true;
            server.halt(false);
        }
    }

    @SubscribeEvent
    public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) throws Exception {
        if (!finished) return;
        TRACE.addAll(COMMITS);
        Files.write(Path.of("edit-trace.csv"), TRACE);
    }

    public static void commit(long column, int sections) {
        long time = started;
        if (time == 0 || column != COLUMN.toLong()) return;
        COMMITS.add("commit," + age + "," + (System.nanoTime()-time) + "," + sections);
    }

    private static void verify(ServerLevel level, Block expected) throws Exception {
        if (!level.getBlockState(POSITION).is(expected)) throw new AssertionError("Vanilla block differs");
        Class<?> serviceType = Class.forName("me.cortex.voxy.server.ServerLodService");
        Object service = method(serviceType, "forServer", MinecraftServer.class).invoke(null, level.getServer());
        Object dimension = method(serviceType, "dimension", ServerLevel.class).invoke(service, level);
        Object engine = method(dimension.getClass(), "world").invoke(dimension);
        Object section = engine.getClass().getMethod("acquireIfExists", int.class, int.class, int.class, int.class)
                .invoke(engine, 0, POSITION.getX() >> 5, POSITION.getY() >> 5, POSITION.getZ() >> 5);
        if (section == null) throw new AssertionError("Missing Voxy section");
        try {
            Class<?> type = section.getClass();
            int index = (int) type.getMethod("getIndex", int.class, int.class, int.class)
                    .invoke(null, POSITION.getX() & 31, POSITION.getY() & 31, POSITION.getZ() & 31);
            long[] data = (long[]) type.getMethod("copyData").invoke(section);
            Object mapper = engine.getClass().getMethod("getMapper").invoke(engine);
            int id = (int) mapper.getClass().getMethod("getBlockId", long.class).invoke(null, data[index]);
            Object state = mapper.getClass().getMethod("getBlockStateFromBlockId", int.class).invoke(mapper, id);
            if (state != expected.defaultBlockState()) throw new AssertionError("Voxy has " + state + ", expected " + expected);
        } finally {
            section.getClass().getMethod("release").invoke(section);
        }
    }

    private static Method method(Class<?> type, String name, Class<?>... parameters) throws ReflectiveOperationException {
        Method method = type.getDeclaredMethod(name, parameters);
        method.setAccessible(true);
        return method;
    }
}
