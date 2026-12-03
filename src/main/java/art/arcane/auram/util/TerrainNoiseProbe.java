package art.arcane.auram.util;

import java.util.concurrent.atomic.LongAdder;

public final class TerrainNoiseProbe {
    public static final boolean ENABLED = Boolean.getBoolean("auram.terrainNoiseProbe");
    public static final LongAdder CREATED = new LongAdder();
    public static final LongAdder REUSED = new LongAdder();
    public static final LongAdder CHUNK_CREATED = new LongAdder();
    public static final LongAdder CHUNK_REUSED = new LongAdder();

    private TerrainNoiseProbe() {}
}
