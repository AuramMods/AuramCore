package art.arcane.auram.mixin.voxy;

import art.arcane.auram.storage.PackedRegion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.File;
import java.io.FilenameFilter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;

@Pseudo
@Mixin(targets = "me.cortex.voxy.commonImpl.importers.WorldImporter", remap = false)
abstract class VoxyPackedRegionImporterMixin {
    @Shadow @Final private AtomicInteger totalChunks;
    @Shadow @Final private AtomicInteger estimatedTotalChunks;
    @Shadow private volatile boolean isRunning;

    @Invoker("importChunkNBT")
    abstract void auram$importChunk(CompoundTag chunk, int regionX, int regionZ);

    @WrapOperation(method = "importRegionDirectoryAsync", at = @At(value = "INVOKE",
            target = "Ljava/io/File;listFiles(Ljava/io/FilenameFilter;)[Ljava/io/File;"))
    private File[] auram$includePackedRegions(File directory, FilenameFilter filter, Operation<File[]> list) {
        return list.call(directory, (FilenameFilter) (parent, name) -> {
            if (name.endsWith(".auram")) return name.matches("r\\.-?\\d{1,7}\\.-?\\d{1,7}\\.auram");
            if (!filter.accept(parent, name)) return false;
            return !Files.isRegularFile(PackedRegion.alternate(parent.toPath().resolve(name)));
        });
    }

    @Inject(method = "importRegionFile", at = @At("HEAD"), cancellable = true)
    private void auram$importPacked(File file, CallbackInfo callback) throws IOException {
        var input = file.toPath();
        if (!file.getName().endsWith(".auram")) {
            input = PackedRegion.alternate(input);
            if (!Files.isRegularFile(input)) return;
        }
        var coords = input.getFileName().toString().split("\\.");
        int regionX = Integer.parseInt(coords[1]);
        int regionZ = Integer.parseInt(coords[2]);
        try (var packed = new PackedRegion(input, false)) {
            for (int group = 0; group < PackedRegion.GROUP_COUNT && isRunning; group++) {
                for (int index = 0; index < PackedRegion.GROUP_SLOTS && isRunning; index++) {
                    byte[] bytes = packed.chunk(PackedRegion.slotInGroup(group, index));
                    if (bytes == null) continue;
                    var tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes)));
                    totalChunks.incrementAndGet();
                    estimatedTotalChunks.incrementAndGet();
                    auram$importChunk(tag, regionX, regionZ);
                }
            }
        }
        callback.cancel();
    }
}
