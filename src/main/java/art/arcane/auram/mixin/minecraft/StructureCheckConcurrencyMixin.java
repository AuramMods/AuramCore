package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.StructureLocks;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2BooleanMap;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Publishes cache entries atomically without holding the cache lock across I/O or terrain probes. */
@Mixin(StructureCheck.class)
public abstract class StructureCheckConcurrencyMixin {
    @Shadow @Final @Mutable private Long2ObjectMap<Object2IntMap<Structure>> loadedChunks;
    @Shadow @Final @Mutable private Map<Structure, Long2BooleanMap> featureChecks;

    @Shadow protected abstract boolean canCreateStructure(ChunkPos pos, Structure structure);
    @Shadow protected abstract StructureCheckResult checkStructureInfo(
            Object2IntMap<Structure> starts, Structure structure, boolean skipReferenced);

    @Unique private final Object auram$structureCache = new Object();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$initializeCaches(CallbackInfo callback) {
        loadedChunks = Long2ObjectMaps.synchronize(loadedChunks, auram$structureCache);
        featureChecks = new ConcurrentHashMap<>();
    }

    @WrapMethod(method = "checkStructureInfo")
    private StructureCheckResult auram$inspectStarts(Object2IntMap<Structure> starts, Structure structure,
            boolean skipReferenced, Operation<StructureCheckResult> original) {
        synchronized (auram$structureCache) {
            return original.call(starts, structure, skipReferenced);
        }
    }

    @WrapMethod(method = "tryLoadFromStorage")
    private @Nullable StructureCheckResult auram$preferLiveStarts(ChunkPos pos, Structure structure,
            boolean skipReferenced, long key, Operation<StructureCheckResult> original) {
        var disk = original.call(pos, structure, skipReferenced, key);
        synchronized (auram$structureCache) {
            var live = loadedChunks.get(key);
            return live == null ? disk : checkStructureInfo(live, structure, skipReferenced);
        }
    }

    @Inject(method = "checkStart", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD, target =
            "Lnet/minecraft/world/level/levelgen/structure/StructureCheck;featureChecks:Ljava/util/Map;"), cancellable = true)
    private void auram$checkUnloadedStart(ChunkPos pos, Structure structure, boolean skipReferenced,
                                        CallbackInfoReturnable<StructureCheckResult> result) {
        long key = pos.toLong();
        synchronized (auram$structureCache) {
            var starts = loadedChunks.get(key);
            if (starts != null) {
                result.setReturnValue(checkStructureInfo(starts, structure, skipReferenced));
                return;
            }
            var checks = featureChecks.get(structure);
            if (checks != null && checks.containsKey(key)) {
                result.setReturnValue(auram$possibility(checks.get(key)));
                return;
            }
        }
        boolean possible = StructureLocks.withGenerationLock(structure, () -> canCreateStructure(pos, structure));
        synchronized (auram$structureCache) {
            var starts = loadedChunks.get(key);
            if (starts != null) {
                result.setReturnValue(checkStructureInfo(starts, structure, skipReferenced));
            } else {
                var checks = featureChecks.computeIfAbsent(structure, ignored -> new Long2BooleanOpenHashMap());
                result.setReturnValue(auram$possibility(checks.computeIfAbsent(key, ignored -> possible)));
            }
        }
    }

    @WrapOperation(method = "tryLoadFromStorage", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/levelgen/structure/StructureCheck;storeFullResults(JLit/unimi/dsi/fastutil/objects/Object2IntMap;)V"))
    private void auram$publishDiskResults(StructureCheck self, long key, Object2IntMap<Structure> starts,
                                          Operation<Void> original) {
        synchronized (auram$structureCache) {
            if (!loadedChunks.containsKey(key)) original.call(self, key, starts);
        }
    }

    @WrapMethod(method = "storeFullResults")
    private void auram$publishResults(long key, Object2IntMap<Structure> starts, Operation<Void> original) {
        synchronized (auram$structureCache) {
            original.call(key, starts);
        }
    }

    @WrapMethod(method = "incrementReference")
    private void auram$incrementReference(ChunkPos pos, Structure structure, Operation<Void> original) {
        synchronized (auram$structureCache) {
            original.call(pos, structure);
        }
    }

    @Unique
    private static StructureCheckResult auram$possibility(boolean possible) {
        return possible ? StructureCheckResult.CHUNK_LOAD_NEEDED : StructureCheckResult.START_NOT_PRESENT;
    }
}
