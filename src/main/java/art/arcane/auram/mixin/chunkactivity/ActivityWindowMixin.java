package art.arcane.auram.mixin.chunkactivity;

import art.arcane.auram.util.ChunkActivityTotal;
import art.arcane.auram.util.ChunkActivityWindow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import toni.chunkactivitytracker.data.ChunkActivityInfo;
import toni.chunkactivitytracker.data.ChunkActivityMap;

import java.util.concurrent.ConcurrentHashMap;

@Mixin(value = ChunkActivityMap.class, remap = false)
abstract class ActivityWindowMixin implements ChunkActivityWindow {
    @Shadow @Final private ConcurrentHashMap<Long, ChunkActivityInfo> chunks;
    @Unique private volatile boolean auram$chunksExposed;

    @Inject(method = "getChunks", at = @At("HEAD"))
    private void auram$allowExternalChunkWrites(CallbackInfoReturnable<?> cir) {
        auram$chunksExposed = true;
    }

    @WrapOperation(method = {
            "createChunkInfo(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/ChunkPos;)Ltoni/chunkactivitytracker/data/ChunkActivityInfo;",
            "createChunkInfo(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/level/chunk/LevelChunk;)Ltoni/chunkactivitytracker/data/ChunkActivityInfo;",
            "getOrCreateChunkInfo"
    }, require = 3, at = @At(value = "INVOKE",
            target = "Ljava/util/concurrent/ConcurrentHashMap;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object auram$replaceChunk(ConcurrentHashMap<?, ?> chunks, Object key, Object value,
                                             Operation<Object> original) {
        Object previous = original.call(chunks, key, value);
        REVISION.incrementAndGet();
        return previous;
    }

    @Override
    public boolean auram$tracksChunkWrites() {
        return !auram$chunksExposed;
    }

    @Override
    public byte auram$scanWindow(ChunkPos center) {
        for (int x = -2; x < 2; x++) {
            for (int z = -2; z < 2; z++) {
                ChunkActivityInfo entry = chunks.get(ChunkPos.asLong(center.x + x, center.z + z));
                if (entry == null) continue;
                if (entry.getClass() != ChunkActivityInfo.class) return UNKNOWN;
                ChunkActivityTotal total = (ChunkActivityTotal) entry;
                if (!total.auram$tracksAllTimeWrites()) return UNKNOWN;
                if (total.auram$totalActivity() > 15L) return ACTIVE;
            }
        }
        return INACTIVE;
    }
}
