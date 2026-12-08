package art.arcane.auram.client.performance;

import art.arcane.auram.weather.client.WeatherClient;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import static org.lwjgl.opengl.GL33C.*;

/** All capture and GL operations run on the client render thread. */
public final class FrameActivity {
    public enum Lane {
        FRAME("Frame", 0xfff7f8ff), FLOOD("Flood fill · host", 0xffffb957),
        VAPOR("Vapor · host", 0xff8edef2), WEATHER("Weather · host", 0xff629bff),
        PARTICLES("Particles · host", 0xffe9a1df), LIGHT("Lighting · GPU", 0xffffdf83),
        FOG("Fog + vapor · GPU", 0xffa5c8fa), RAIN("Rain + post · GPU", 0xff77dca8),
        FLOOD_GPU("Flood fill · GPU", 0xffeda566),
        WORLD("World render · host", 0xff9ed7b5), TICK("Client tick · host", 0xffe6d69c),
        SHADOW("Shadows · host", 0xffbea5f7), TERRAIN("Near terrain · host", 0xffa8c47d),
        UPLOAD("Chunk upload · host", 0xffe29390), LOD("Voxy opaque · host", 0xff63c4ac),
        ATLAS("Texture tick · host", 0xffdfbc93), PRESENT("Swap + events · host", 0xff96bad7),
        LIMIT("FPS limiter · host", 0xffc2a9a1);
        final String label;
        final int color;
        Lane(String label, int color) { this.label = label; this.color = color; }
    }
    static final Lane[] LANES = Lane.values();
    static final long BIN = 100_000_000L;
    static final Frame[] history = new Frame[100];
    static final long[][] maxima = new long[history.length][LANES.length];
    static final SecondPeaks second = new SecondPeaks();
    static final class Frame {
        final long start;
        long bin = Long.MIN_VALUE;
        final long[] ns = new long[LANES.length];
        boolean moving, turning, wet;
        Frame(long start) { this.start = start; }
    }
    private record Query(int id, Frame frame, Lane lane) {}
    private static final ArrayDeque<Query> pending = new ArrayDeque<>();
    private static final ArrayDeque<Integer> idle = new ArrayDeque<>();
    private static final Map<Integer, Lane> programs = new HashMap<>();
    private static Query activeQuery;
    private static Frame frame;
    private static boolean enabled;
    private static Object world;
    private static double x, y, z;
    private static float yaw, pitch;

    private FrameActivity() {}
    public static boolean enabled() { return enabled; }
    public static void toggle() {
        enabled = !enabled;
        clear();
    }
    private static void clear() {
        frame = null;
        second.reset();
        java.util.Arrays.fill(history, null);
        while (!pending.isEmpty()) glDeleteQueries(pending.remove().id);
        while (!idle.isEmpty()) glDeleteQueries(idle.remove());
        world = null;
    }
    public static void frameStart() {
        if (!enabled) return;
        var mc = Minecraft.getInstance();
        if (mc.level != world) clear();
        world = mc.level;
        if (world == null || mc.player == null) return;
        long now = System.nanoTime();
        collect();
        var camera = mc.gameRenderer.getMainCamera();
        var pos = camera.getPosition();
        if (frame != null) {
            frame.ns[0] = now - frame.start;
            frame.bin = now / BIN;
            frame.moving = pos.distanceToSqr(x, y, z) > 0.00001;
            frame.turning = Math.abs(Mth.wrapDegrees(camera.getYRot() - yaw)) + Math.abs(camera.getXRot() - pitch) > 0.1;
            frame.wet = WeatherClient.shaderPrecipitation(pos.x, pos.z) > 0.05;
            int index = Math.floorMod(frame.bin, history.length);
            Frame previous = history[index];
            if (previous == null || previous.bin != frame.bin) java.util.Arrays.fill(maxima[index], 0);
            if (previous == null || previous.bin != frame.bin || previous.ns[0] < frame.ns[0]) history[index] = frame;
            for (int i = 0; i < LANES.length; i++) maxima[index][i] = Math.max(maxima[index][i], frame.ns[i]);
        }
        x = pos.x; y = pos.y; z = pos.z;
        yaw = camera.getYRot(); pitch = camera.getXRot();
        second.update(now / BIN, history, maxima);
        frame = new Frame(now);
    }
    public static long start() { return frame == null ? 0 : System.nanoTime(); }
    public static void finish(Lane lane, long start) {
        if (start != 0 && frame != null) frame.ns[lane.ordinal()] += System.nanoTime() - start;
    }
    public static void program(int id, String name) {
        String pass = name.substring(name.lastIndexOf('/') + 1);
        Lane lane = switch (pass) {
            case "composite1", "composite2" -> Lane.LIGHT;
            case "composite", "composite3" -> Lane.FOG;
            case "composite12" -> Lane.RAIN;
            case "shadowcomp" -> Lane.FLOOD_GPU;
            default -> null;
        };
        programs.remove(id);
        if (lane != null) programs.put(id, lane);
    }

    public static void forget(int id) { programs.remove(id); }
    public static boolean beginProgram() {
        return beginGpu(currentLane());
    }
    public static Lane currentLane() {
        if (frame == null || !art.arcane.auram.weather.client.WeatherTexture.isAuramBliss()) return null;
        return programs.get(glGetInteger(GL_CURRENT_PROGRAM));
    }
    public static boolean beginGpu(Lane lane) {
        if (lane == null || frame == null || activeQuery != null || pending.size() >= 96) return false;
        if (glGetQueryi(GL_TIME_ELAPSED, GL_CURRENT_QUERY) != 0) return false;
        int id = idle.isEmpty() ? glGenQueries() : idle.remove();
        glBeginQuery(GL_TIME_ELAPSED, id);
        activeQuery = new Query(id, frame, lane);
        return true;
    }
    public static void endGpu(boolean started) {
        if (!started) return;
        glEndQuery(GL_TIME_ELAPSED);
        pending.add(activeQuery);
        activeQuery = null;
    }
    private static void collect() {
        while (!pending.isEmpty()) {
            var q = pending.peek();
            if (glGetQueryObjecti(q.id, GL_QUERY_RESULT_AVAILABLE) == 0) break;
            int lane = q.lane.ordinal();
            q.frame.ns[lane] += glGetQueryObjectui64(q.id, GL_QUERY_RESULT);
            int index = Math.floorMod(q.frame.bin, history.length);
            if (history[index] != null && history[index].bin == q.frame.bin) {
                maxima[index][lane] = Math.max(maxima[index][lane], q.frame.ns[lane]);
            }
            idle.add(pending.remove().id);
        }
    }
}
