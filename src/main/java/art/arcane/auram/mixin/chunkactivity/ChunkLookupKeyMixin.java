package art.arcane.auram.mixin.chunkactivity;

import it.unimi.dsi.fastutil.HashCommon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "toni.chunkactivitytracker.data.ChunkActivityMap", remap = false)
abstract class ChunkLookupKeyMixin {
    @Unique private static final ThreadLocal<Long[]> auram$chunkKeys = ThreadLocal.withInitial(() -> new Long[128]);

    @Redirect(method = "getChunkInfo", at = @At(value = "INVOKE", target = "Ljava/lang/Long;valueOf(J)Ljava/lang/Long;"))
    private static Long auram$reuseChunkKey(long packed) {
        Long[] keys = auram$chunkKeys.get();
        int slot = (int) HashCommon.mix(packed) & (keys.length - 1);
        Long boxed = keys[slot];
        if (boxed == null || boxed.longValue() != packed) {
            boxed = Long.valueOf(packed);
            keys[slot] = boxed;
        }
        return boxed;
    }
}
