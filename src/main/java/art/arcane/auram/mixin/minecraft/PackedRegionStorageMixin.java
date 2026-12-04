package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.storage.PackedRegion;
import art.arcane.auram.storage.RegionCompression;
import art.arcane.auram.storage.RegionStorageGate;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StreamTagVisitor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.locks.ReentrantLock;

@Mixin(RegionFileStorage.class)
abstract class PackedRegionStorageMixin implements RegionStorageGate {
    @Shadow @Final private Path folder;
    @Shadow @Final private boolean sync;
    @Shadow @Final private Long2ObjectLinkedOpenHashMap<RegionFile> regionCache;
    @Unique private final ReentrantLock auram$lock = new ReentrantLock();
    @Unique private final Long2ObjectLinkedOpenHashMap<PackedRegion> auram$packed = new Long2ObjectLinkedOpenHashMap<>();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void auram$registerStorage(Path folder, boolean sync, CallbackInfo callback) {
        RegionCompression.register(folder, this);
    }

    @Unique
    private Path auram$anvil(ChunkPos pos) {
        return folder.resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
    }

    @Unique
    private boolean auram$newRegion(ChunkPos pos) throws IOException {
        if (!folder.endsWith("region") || !RegionCompression.writesPacked()
                || regionCache.containsKey(ChunkPos.asLong(pos.getRegionX(), pos.getRegionZ()))) return false;
        try {
            Files.readAttributes(auram$anvil(pos), java.nio.file.attribute.BasicFileAttributes.class);
            return false;
        } catch (java.nio.file.NoSuchFileException absent) {
            return true;
        }
    }

    @Unique
    private PackedRegion auram$open(ChunkPos pos, boolean create) throws IOException {
        if (!folder.endsWith("region")) return null;
        var source = auram$anvil(pos);
        RegionCompression.accessed(source);
        long key = ChunkPos.asLong(pos.getRegionX(), pos.getRegionZ());
        var region = auram$packed.getAndMoveToFirst(key);
        if (region != null) return region;
        Path path = PackedRegion.alternate(source);
        try {
            region = new PackedRegion(path, true);
        } catch (java.nio.file.NoSuchFileException absent) {
            if (!create || !auram$newRegion(pos)) return null;
            Files.createDirectories(folder);
            try {
                region = PackedRegion.create(path);
            } catch (AtomicMoveNotSupportedException unsupported) {
                return null;
            }
        }
        try {
            if (auram$packed.size() >= 8) auram$packed.removeLast().close();
            auram$packed.putAndMoveToFirst(key, region);
            return region;
        } catch (IOException | RuntimeException failure) {
            try { region.close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    @WrapMethod(method = "read")
    private CompoundTag auram$readPacked(ChunkPos pos, Operation<CompoundTag> original) throws IOException {
        auram$lock.lock();
        try {
            var region = auram$open(pos, false);
            if (region == null) return auram$newRegion(pos) ? null : original.call(pos);
            byte[] bytes = region.chunk(PackedRegion.slot(pos.x, pos.z));
            return bytes == null ? null : NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes)));
        } finally {
            auram$lock.unlock();
        }
    }

    @WrapMethod(method = "scanChunk")
    private void auram$scanPacked(ChunkPos pos, StreamTagVisitor visitor, Operation<Void> original) throws IOException {
        auram$lock.lock();
        try {
            var region = auram$open(pos, false);
            if (region == null) {
                if (!auram$newRegion(pos)) original.call(pos, visitor);
            }
            else {
                byte[] bytes = region.chunk(PackedRegion.slot(pos.x, pos.z));
                if (bytes != null) NbtIo.parse(new DataInputStream(new ByteArrayInputStream(bytes)), visitor);
            }
        } finally {
            auram$lock.unlock();
        }
    }

    @WrapMethod(method = "write")
    private void auram$writePacked(ChunkPos pos, CompoundTag tag, Operation<Void> original) throws IOException {
        auram$lock.lock();
        try {
            var region = auram$open(pos, tag != null);
            if (region == null) {
                if (tag != null || !auram$newRegion(pos)) original.call(pos, tag);
            }
            else {
                byte[] bytes = null;
                if (tag != null) {
                    var buffer = new ByteArrayOutputStream();
                    NbtIo.write(tag, new DataOutputStream(buffer));
                    bytes = buffer.toByteArray();
                }
                region.append(PackedRegion.slot(pos.x, pos.z), bytes, sync);
            }
        } finally {
            auram$lock.unlock();
        }
    }

    @WrapMethod(method = "flush")
    private void auram$flushPacked(Operation<Void> original) throws IOException {
        auram$lock.lock();
        try {
            for (var region : auram$packed.values()) region.flush();
            original.call();
        } finally {
            auram$lock.unlock();
        }
    }

    @WrapMethod(method = "close")
    private void auram$closePacked(Operation<Void> original) throws IOException {
        auram$lock.lock();
        try {
            RegionCompression.unregister(folder, this);
            var errors = new net.minecraft.util.ExceptionCollector<IOException>();
            for (var region : auram$packed.values()) {
                try { region.close(); } catch (IOException failure) { errors.add(failure); }
            }
            auram$packed.clear();
            try { original.call(); } catch (Exception failure) {
                if (failure instanceof IOException error) errors.add(error);
                else throw failure;
            }
            errors.throwIfPresent();
        } finally {
            auram$lock.unlock();
        }
    }

    @Override
    public boolean auram$publish(RegionCompression.Job job, Path staged) throws IOException {
        if (!auram$lock.tryLock()) return false;
        try {
            if (!job.current()) return false;
            if (staged == null) return true;
            long key = ChunkPos.asLong(job.regionX(), job.regionZ());
            var packed = auram$packed.remove(key);
            if (packed != null) packed.close();
            var anvil = regionCache.remove(key);
            if (anvil != null) anvil.close();
            Files.move(staged, job.target(), java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return true;
        } finally {
            auram$lock.unlock();
        }
    }
}
