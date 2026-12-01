package art.arcane.auram.mixin.minecraft;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.chunk.storage.IOWorker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(IOWorker.class)
abstract class IOWorkerPendingReadMixin {
    // Copy on the I/O mailbox, before the caller can mutate the tag while it is still queued for writing.
    // The second Optional wraps freshly decoded disk data and already belongs to the reader.
    @ModifyArg(method = {"m_223494_", "lambda$loadAsync$4"}, at = @At(value = "INVOKE",
            target = "Ljava/util/Optional;ofNullable(Ljava/lang/Object;)Ljava/util/Optional;", ordinal = 0),
            remap = false)
    private Object auram$copyPendingData(Object data) {
        return data == null ? null : ((CompoundTag) data).copy();
    }
}
