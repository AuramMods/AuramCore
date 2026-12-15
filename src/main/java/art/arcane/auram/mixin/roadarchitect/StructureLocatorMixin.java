package art.arcane.auram.mixin.roadarchitect;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "net.oxcodsnet.roadarchitect.util.StructureLocator", remap = false)
abstract class StructureLocatorMixin {
    @ModifyArg(method = "scanGridAsync(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;IILjava/util/List;)Ljava/util/List;",
            at = @At(value = "INVOKE", target = "Lnet/oxcodsnet/roadarchitect/util/StructureLocator;scanGridAsync("
                    + "Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;IILjava/util/List;Z)Ljava/util/List;"),
            index = 5, require = 0)
    private static boolean auram$deferUnconfirmedStartsUntilGeneration(boolean allowChunkLoads) {
        return false;
    }

    @WrapOperation(method = "resolveCandidatesOnMainThread", at = @At(value = "INVOKE",
            target = "Lnet/oxcodsnet/roadarchitect/util/StructureLocator;getOrCreateNegativeCache("
                    + "Lnet/minecraft/server/level/ServerLevel;)Lit/unimi/dsi/fastutil/longs/LongOpenHashSet;"), require = 0)
    private static LongOpenHashSet auram$scanLocalNegatives(ServerLevel level, Operation<LongOpenHashSet> original,
            @Local(argsOnly = true) boolean allowChunkLoads) {
        return allowChunkLoads ? original.call(level) : new LongOpenHashSet();
    }

    @WrapOperation(method = "resolveCandidatesOnMainThread", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/StructureManager;m_220473_(Lnet/minecraft/world/level/ChunkPos;"
                    + "Lnet/minecraft/world/level/levelgen/structure/Structure;Z)"
                    + "Lnet/minecraft/world/level/levelgen/structure/StructureCheckResult;"), require = 0)
    private static StructureCheckResult auram$existingStarts(StructureManager manager, ChunkPos pos,
            Structure structure, boolean skipKnown, Operation<StructureCheckResult> original,
            @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) boolean allowChunkLoads,
            @Share("unconfirmed") LocalRef<LongOpenHashSet> unconfirmed) {
        if (allowChunkLoads) return original.call(manager, pos, structure, skipKnown);
        long key = pos.toLong();
        if (unconfirmed.get() != null && unconfirmed.get().contains(key)) return StructureCheckResult.CHUNK_LOAD_NEEDED;

        var holder = ((VisibleChunks) level.getChunkSource().chunkMap).auram$visibleChunk(key);
        var chunk = holder == null ? null : holder.getLastAvailable();
        if (chunk != null && chunk.getStatus().isOrAfter(ChunkStatus.STRUCTURE_STARTS)) {
            var start = chunk.getStartForStructure(structure);
            return start != null && start.isValid() && (!skipKnown || start.getReferences() == 0)
                    ? StructureCheckResult.START_PRESENT : StructureCheckResult.START_NOT_PRESENT;
        }

        var check = (StructureCheckAccess) ((StructureManagerAccess) manager).auram$structureCheck();
        if (check.auram$knownStarts().containsKey(key)) return original.call(manager, pos, structure, skipKnown);
        var result = check.auram$readStarts(pos, structure, skipKnown, key);
        if (result != null && result != StructureCheckResult.CHUNK_LOAD_NEEDED) return result;

        if (unconfirmed.get() == null) unconfirmed.set(new LongOpenHashSet());
        unconfirmed.get().add(key);
        return StructureCheckResult.CHUNK_LOAD_NEEDED;
    }
}
