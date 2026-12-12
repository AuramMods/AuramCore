package art.arcane.auram.weather.client;

import com.mojang.blaze3d.platform.GlStateManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.levelgen.Heightmap;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.system.MemoryUtil;

import java.nio.FloatBuffer;

import static art.arcane.auram.weather.client.WeatherClient.CELL_STRIDE;
import static art.arcane.auram.weather.client.WeatherClient.FIELD_CHANNELS;
import static net.irisshaders.iris.gl.uniform.UniformUpdateFrequency.PER_FRAME;
import static org.lwjgl.opengl.GL11C.*;
import static org.lwjgl.opengl.GL12C.GL_CLAMP_TO_EDGE;
import static org.lwjgl.opengl.GL12C.GL_TEXTURE_MAX_LEVEL;
import static org.lwjgl.opengl.GL15C.glBindBuffer;
import static org.lwjgl.opengl.GL21C.GL_PIXEL_UNPACK_BUFFER;
import static org.lwjgl.opengl.GL21C.GL_PIXEL_UNPACK_BUFFER_BINDING;
import static org.lwjgl.opengl.GL30C.GL_RGBA32F;
import static org.lwjgl.opengl.GL30C.glGenerateMipmap;

public final class WeatherTexture {
    public static final String SAMPLER = "auramWeather";
    public static final int CLOUD_LOD = 2;
    private static final int TILE = WeatherClient.TILE;
    private static final int ROOF_SIDE = 128;
    private static final int[] UNPACK_PARAMETERS = {
            GL_UNPACK_ALIGNMENT, GL_UNPACK_ROW_LENGTH, GL_UNPACK_SKIP_PIXELS, GL_UNPACK_SKIP_ROWS
    };
    private static final int[] PRIOR_UNPACK = new int[UNPACK_PARAMETERS.length];
    private static final FloatBuffer ROOF_BUFFER = BufferUtils.createFloatBuffer(ROOF_SIDE * ROOF_SIDE * 4);
    private static final FloatBuffer TILE_BUFFER = BufferUtils.createFloatBuffer(TILE * TILE * 4);
    private static final Long2ObjectOpenHashMap<WeatherClient.Frame> UPLOADED = new Long2ObjectOpenHashMap<>();
    private static final Vector3f GRID = new Vector3f();
    private static final Vector3f ROOF = new Vector3f();
    private static float nextRoofRefresh;
    private static final Vector4f BOUNDS = new Vector4f();
    private static int texture;
    private static int originX;
    private static int originZ;
    private static int side;
    private static long windowId;
    private static int uploadedRevision;
    private static boolean active;
    private static boolean hasField;
    private static float time;

    private WeatherTexture() {}

    public static void uniforms(UniformHolder uniforms) {
        uniforms.uniform1b(PER_FRAME, "auramWeatherActive", () -> active);
        uniforms.uniform1b(PER_FRAME, "auramWeatherHasField", () -> hasField);
        uniforms.uniform3f(PER_FRAME, "auramWeatherGrid", () -> GRID);
        uniforms.uniform4f(PER_FRAME, "auramWeatherBounds", () -> BOUNDS);
        uniforms.uniform1f(PER_FRAME, "auramWeatherTime", () -> time);
        uniforms.uniform3f(PER_FRAME, "auramWeatherRoof", () -> ROOF);
    }

    public static int texture() {
        return texture;
    }

    public static void prepareFrame() {
        hasField = WeatherClient.hasWeather();
        active = hasField && !WeatherClient.clear;
        if (!hasField) {
            if (texture != 0) {
                GlStateManager._deleteTexture(texture);
                texture = 0;
                UPLOADED.clear();
                side = 0;
                ROOF.zero();
            }
            return;
        }

        var window = WeatherClient.window;
        int minX = window.x() - window.radius();
        int minZ = window.z() - window.radius();
        int nextX = Math.floorDiv(minX, TILE) * TILE;
        int nextZ = Math.floorDiv(minZ, TILE) * TILE;
        int nextSide = ((2 * window.radius() + 1 + (TILE - 1) * 2) / TILE) * TILE;
        time = WeatherClient.seconds();
        var camera = Minecraft.getInstance().getCameraEntity();
        int roofX = camera == null ? 0 : (((int) Math.floor(camera.getX()) & ~15) - ROOF_SIDE / 2);
        int roofZ = camera == null ? 0 : (((int) Math.floor(camera.getZ()) & ~15) - ROOF_SIDE / 2);
        boolean needsRoof = camera != null && (time >= nextRoofRefresh || ROOF.x != roofX || ROOF.y != roofZ);
        boolean changed = uploadedRevision != WeatherClient.revision;
        boolean allocate = texture == 0 || side != nextSide || originX != nextX || originZ != nextZ
                || windowId != window.id()
                || changed && UPLOADED.keySet().longStream().anyMatch(key -> !WeatherClient.FRAMES.containsKey(key));
        GRID.set(nextX, nextZ, nextSide);
        BOUNDS.set(minX, minZ, window.x() + window.radius() + 1, window.z() + window.radius() + 1);
        if (camera == null) {
            ROOF.zero();
        }
        if (!allocate && !changed && !needsRoof) {
            return;
        }

        int bound = glGetInteger(GL_TEXTURE_BINDING_2D);
        int unpack = glGetInteger(GL_PIXEL_UNPACK_BUFFER_BINDING);
        if (texture == 0) {
            texture = GlStateManager._genTexture();
        }
        for (int i = 0; i < UNPACK_PARAMETERS.length; i++) {
            PRIOR_UNPACK[i] = glGetInteger(UNPACK_PARAMETERS[i]);
            glPixelStorei(UNPACK_PARAMETERS[i], i == 0 ? 4 : 0);
        }
        try {
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
            GlStateManager._bindTexture(texture);
            if (allocate) {
                originX = nextX;
                originZ = nextZ;
                side = nextSide;
                windowId = window.id();
                UPLOADED.clear();
                allocate();
            }
            if (allocate || changed) {
                boolean tilesUploaded = uploadChangedTiles();
                if (allocate || tilesUploaded) {
                    glGenerateMipmap(GL_TEXTURE_2D);
                }
                uploadedRevision = WeatherClient.revision;
            }
            if (camera != null && (allocate || needsRoof)) {
                updateRoof(roofX, roofZ);
            }
        } finally {
            for (int i = 0; i < UNPACK_PARAMETERS.length; i++) {
                glPixelStorei(UNPACK_PARAMETERS[i], PRIOR_UNPACK[i]);
            }
            GlStateManager._bindTexture(bound);
            glBindBuffer(GL_PIXEL_UNPACK_BUFFER, unpack);
        }
    }

    private static void allocate() {
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        // The three field planes and roof plane align at every level we generate.
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, CLOUD_LOD);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        int width = Math.max(ROOF_SIDE, side);
        int height = side * 3 + ROOF_SIDE;
        FloatBuffer empty = MemoryUtil.memCallocFloat(width * height * 4);
        try {
            glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA32F, width, height, 0, GL_RGBA, GL_FLOAT, empty);
        } finally {
            MemoryUtil.memFree(empty);
        }
    }

    private static void updateRoof(int x, int z) {
        var source = Minecraft.getInstance().level.getChunkSource();
        ROOF_BUFFER.clear();
        for (int dz = 0; dz < ROOF_SIDE; dz += TILE) {
            for (int dx = 0; dx < ROOF_SIDE; dx += TILE) {
                var column = source.getChunkNow((x + dx) >> 4, (z + dz) >> 4);
                for (int j = 0; j < TILE; j++) {
                    for (int i = 0; i < TILE; i++) {
                        int index = ((dz + j) * ROOF_SIDE + dx + i) * 4;
                        float ceiling = column == null ? -32768 :
                                column.getHeight(Heightmap.Types.MOTION_BLOCKING, i, j) + 1;
                        ROOF_BUFFER.put(index, ceiling);
                    }
                }
            }
        }
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, side * 3, ROOF_SIDE, ROOF_SIDE, GL_RGBA, GL_FLOAT, ROOF_BUFFER);
        ROOF.set(x, z, 1);
        nextRoofRefresh = time + 0.25f;
    }

    private static boolean uploadChangedTiles() {
        boolean uploaded = false;
        for (var entry : WeatherClient.FRAMES.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            WeatherClient.Frame frame = entry.getValue();
            if (UPLOADED.get(key) == frame) {
                continue;
            }
            int x = frame.x() * TILE - originX;
            int z = frame.z() * TILE - originZ;
            uploadFields(x, z, frame.previous());
            uploadFields(x, z + side, frame.values());
            TILE_BUFFER.clear();
            for (int cell = 0; cell < TILE * TILE; cell++) {
                int pressure = cell * CELL_STRIDE + FIELD_CHANNELS;
                TILE_BUFFER.put(frame.arrived()).put(1 / frame.duration())
                        .put(frame.previous()[pressure]).put(frame.values()[pressure]);
            }
            TILE_BUFFER.flip();
            glTexSubImage2D(GL_TEXTURE_2D, 0, x, z + side * 2, TILE, TILE, GL_RGBA, GL_FLOAT, TILE_BUFFER);
            UPLOADED.put(key, frame);
            uploaded = true;
        }
        return uploaded;
    }

    private static void uploadFields(int x, int z, float[] values) {
        TILE_BUFFER.clear();
        for (int offset = 0; offset < values.length; offset += CELL_STRIDE) {
            TILE_BUFFER.put(values, offset, FIELD_CHANNELS);
        }
        TILE_BUFFER.flip();
        glTexSubImage2D(GL_TEXTURE_2D, 0, x, z, TILE, TILE, GL_RGBA, GL_FLOAT, TILE_BUFFER);
    }
}
