package art.arcane.auram.vapor.client;

import art.arcane.auram.field.VoxelGrid.Position;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;

import static art.arcane.auram.vapor.client.VaporWeatherWind.ROOF_SIDE;

final class RoofCapture {
    private final long[][] packed = new long[(ROOF_SIDE / 16) * (ROOF_SIDE / 16)][];
    private VaporWeatherWind.Roof previous;
    private int minimum;
    private int height;
    private boolean valid;

    VaporWeatherWind.Roof capture(ClientLevel level, Position origin) {
        String mode = mode();
        long start = System.nanoTime();
        var prior = previous;
        var result = mode.equals("stock") ? VaporWeatherWind.Roof.capture(level, origin) : cached(level, origin);
        long elapsed = System.nanoTime() - start;
        if (mode.equals("stock")) valid = false;
        boolean reused = prior == result;
        System.out.printf("QA_ROOF %s reuse=%d ns=%d epochMs=%d%n", mode, reused ? 1 : 0, elapsed, System.currentTimeMillis());
        if (mode.equals("proof")) {
            var reference = VaporWeatherWind.Roof.capture(level, origin);
            if (reference.x() != result.x() || reference.z() != result.z()
                    || !Arrays.equals(reference.firstExposedY(), result.firstExposedY())) {
                throw new AssertionError("Motion-blocking height snapshot differs at " + origin);
            }
            System.out.printf("QA_ROOF_PARITY words=%d reused=%s%n", reference.firstExposedY().length, reused);
        }
        return result;
    }

    private long nextModeRead;
    private String currentMode = "stock";
    private String mode() {
        long now = System.nanoTime();
        if (now >= nextModeRead) {
            nextModeRead = now + 500000000L;
            var file = java.nio.file.Path.of("bliss-vapor-input");
            try {
                currentMode = java.nio.file.Files.exists(file) ? java.nio.file.Files.readString(file).trim() : "stock";
            } catch (java.io.IOException ex) { throw new RuntimeException(ex); }
        }
        return currentMode;
    }

    private VaporWeatherWind.Roof cached(ClientLevel level, Position origin) {
        int x = origin.x() & -16;
        int z = origin.z() & -16;
        boolean same = valid && previous.covers(origin) && minimum == level.getMinBuildHeight() && height == level.getHeight();
        boolean cacheable = true;
        int index = 0;
        var chunks = level.getChunkSource();
        for (int dz = 0; dz < ROOF_SIDE; dz += 16) {
            for (int dx = 0; dx < ROOF_SIDE; dx += 16, index++) {
                var chunk = chunks.getChunkNow((x + dx) >> 4, (z + dz) >> 4);
                long[] data = null;
                if (chunk != null) {
                    if (chunk.getClass() != LevelChunk.class || !chunk.hasPrimedHeightmap(Heightmap.Types.MOTION_BLOCKING)
                            || chunk.getMinBuildHeight() != level.getMinBuildHeight() || chunk.getHeight() != level.getHeight()) {
                        cacheable = false;
                        continue;
                    }
                    data = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.MOTION_BLOCKING).getRawData();
                }
                if (!Arrays.equals(packed[index], data)) {
                    packed[index] = data == null ? null : data.clone();
                    same = false;
                }
            }
        }
        if (!same || !cacheable) previous = VaporWeatherWind.Roof.capture(level, origin);
        minimum = level.getMinBuildHeight();
        height = level.getHeight();
        valid = cacheable;
        return previous;
    }
}
