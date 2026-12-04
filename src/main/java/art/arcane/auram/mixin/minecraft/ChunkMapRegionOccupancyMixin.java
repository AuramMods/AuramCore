package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.storage.RegionOccupancy;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkMap.class)
abstract class ChunkMapRegionOccupancyMixin implements RegionOccupancy {
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> updatingChunkMap;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<ChunkHolder> pendingUnloads;

    @Override
    public boolean auram$hasRegionTickets(int regionX, int regionZ) {
        int startX = regionX << 5;
        int startZ = regionZ << 5;
        for (int offsetZ = 0; offsetZ < 32; offsetZ++) {
            for (int offsetX = 0; offsetX < 32; offsetX++) {
                long pos = ChunkPos.asLong(startX + offsetX, startZ + offsetZ);
                if (updatingChunkMap.containsKey(pos) || pendingUnloads.containsKey(pos)) return true;
            }
        }
        return false;
    }
}
