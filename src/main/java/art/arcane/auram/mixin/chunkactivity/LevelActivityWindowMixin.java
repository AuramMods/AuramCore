package art.arcane.auram.mixin.chunkactivity;

import art.arcane.auram.util.ChunkActivityWindow;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ServerLevel.class)
abstract class LevelActivityWindowMixin implements ChunkActivityWindow.Owner {
    @Unique private ChunkActivityWindow auram$map;
    @Unique private Long2ByteOpenHashMap auram$windows;
    @Unique private long auram$revision;
    @Unique private int auram$tick;

    @Override
    public byte auram$activityNear(ChunkActivityWindow map, ChunkPos center, int tick) {
        if (!map.auram$tracksChunkWrites()) return ChunkActivityWindow.UNKNOWN;
        long revision = ChunkActivityWindow.REVISION.get();
        if (auram$windows == null) {
            auram$windows = new Long2ByteOpenHashMap();
        } else if (map != auram$map || tick != auram$tick || revision != auram$revision) {
            auram$windows.clear();
        }
        auram$map = map;
        auram$tick = tick;
        auram$revision = revision;
        long key = center.toLong();
        byte result = auram$windows.get(key);
        if (result == ChunkActivityWindow.UNKNOWN) {
            result = map.auram$scanWindow(center);
            if (result != ChunkActivityWindow.UNKNOWN) auram$windows.put(key, result);
        }
        return result;
    }
}
