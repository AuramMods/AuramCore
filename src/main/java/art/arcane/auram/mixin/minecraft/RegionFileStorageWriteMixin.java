package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.internal.util.RegionWriteAbort;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.DataOutputStream;

@Mixin(RegionFileStorage.class)
abstract class RegionFileStorageWriteMixin {
    // The second close is the try-with-resources exception handler. Close the compressor as usual
    // so it releases its resources, but discard the incomplete chunk instead of replacing the old record.
    @WrapOperation(method = "write", at = @At(value = "INVOKE",
            target = "Ljava/io/DataOutputStream;close()V", ordinal = 1))
    private void auram$discardFailedRecord(DataOutputStream stream, Operation<Void> close) {
        RegionWriteAbort.discardOnClose(() -> close.call(stream));
    }
}
