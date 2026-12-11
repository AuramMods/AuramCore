package art.arcane.auram.mixin.entityculling;

import java.util.Arrays;
import java.util.BitSet;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "dev.tr7zw.entityculling.versionless.occlusionculling.cache.OptimisticArrayCache", remap = false)
abstract class OcclusionCacheMixin {
    @Shadow @Final private int[] dirty;
    @Shadow private int dirtyCount;
    @Shadow private boolean dirtyOverflow;
    @Shadow private int entry;
    @Unique private final BitSet auram$dirtyPages = new BitSet();

    @Inject(method = "markDirty", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Ldev/tr7zw/entityculling/versionless/occlusionculling/cache/OptimisticArrayCache;dirtyOverflow:Z"))
    private void auram$startTrackingPages(CallbackInfo ci) {
        for (int i = 0; i < dirtyCount; i++) auram$dirtyPages.set(dirty[i] >>> 8);
        auram$dirtyPages.set(entry >>> 8);
    }

    @Inject(method = "markDirty", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Ldev/tr7zw/entityculling/versionless/occlusionculling/cache/OptimisticArrayCache;dirtyOverflow:Z"))
    private void auram$trackNewByte(CallbackInfo ci) {
        if (dirtyOverflow) auram$dirtyPages.set(entry >>> 8);
    }

    @Redirect(method = "resetCache", at = @At(value = "INVOKE", target = "Ljava/util/Arrays;fill([BB)V"))
    private void auram$clearTouchedPages(byte[] cache, byte value) {
        int start = auram$dirtyPages.nextSetBit(0);
        while (start >= 0) {
            int end = auram$dirtyPages.nextClearBit(start);
            Arrays.fill(cache, start << 8, (int) Math.min(cache.length, (long) end << 8), value);
            start = auram$dirtyPages.nextSetBit(end);
        }
        auram$dirtyPages.clear();
    }
}
