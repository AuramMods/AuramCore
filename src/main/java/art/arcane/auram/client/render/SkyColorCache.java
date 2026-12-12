package art.arcane.auram.client.render;

import net.minecraft.world.phys.Vec3;

public final class SkyColorCache {
    private static final ThreadLocal<SkyColorCache> LOCAL = ThreadLocal.withInitial(SkyColorCache::new);
    private static final int SLOTS = 64;
    private final int[] keys = new int[SLOTS];
    private final Vec3[] colors = new Vec3[SLOTS];

    private SkyColorCache() {}

    public static Vec3 fromRgb(int packed) {
        SkyColorCache cache = LOCAL.get();
        int slot = (packed ^ (packed >>> 8) ^ (packed >>> 16)) & (SLOTS - 1);
        Vec3 color = cache.colors[slot];
        if (color == null || cache.keys[slot] != packed) {
            color = Vec3.fromRGB24(packed);
            cache.keys[slot] = packed;
            cache.colors[slot] = color;
        }
        return color;
    }
}
