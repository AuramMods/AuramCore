package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.ParallelWorldgenWork;
import art.arcane.auram.util.WorldgenToggles;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ChunkTaskPriorityQueueSorter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.thread.ProcessorHandle;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

@Mixin(ChunkMap.class)
public abstract class ParallelWorldgenMixin {
    @Shadow @Final ServerLevel level;
    @Shadow private ChunkGenerator generator;

    @Unique private List<ProcessorHandle<ChunkTaskPriorityQueueSorter.Message<Runnable>>> auram$worldgenLanes = List.of();

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "net/minecraft/server/level/ChunkTaskPriorityQueueSorter"))
    private ChunkTaskPriorityQueueSorter auram$addWorldgenLanes(List<ProcessorHandle<?>> processors,
            Executor workers, int maxTickets, Operation<ChunkTaskPriorityQueueSorter> original) {
        if (level.dimension() != Level.OVERWORLD || generator.getClass() != NoiseBasedChunkGenerator.class) {
            return original.call(processors, workers, maxTickets);
        }
        int laneCount = Math.max(1, Runtime.getRuntime().availableProcessors() - 1);
        List<ProcessorHandle<?>> registrations = new ArrayList<>(processors);
        List<ProcessorHandle<Runnable>> lanes = new ArrayList<>(laneCount);
        for (int index = 0; index < laneCount; index++) {
            var lane = ProcessorHandle.<Runnable>of("auram-worldgen-" + index, workers::execute);
            lanes.add(lane);
            registrations.add(lane);
        }
        var sorter = original.call(registrations, workers, maxTickets);
        auram$worldgenLanes = lanes.stream().map(lane -> sorter.getProcessor(lane, false)).toList();
        return sorter;
    }

    @ModifyArg(method = "scheduleChunkGeneration", index = 1, at = @At(value = "INVOKE", target =
            "Ljava/util/concurrent/CompletableFuture;thenComposeAsync(Ljava/util/function/Function;Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;"))
    private Executor auram$parallelStep(Executor worldgenQueue, @Local(argsOnly = true) ChunkHolder holder,
                                        @Local(argsOnly = true) ChunkStatus status) {
        if (auram$worldgenLanes.isEmpty() || !WorldgenToggles.parallelWorldgen || !auram$isParallelStep(status)) {
            return worldgenQueue;
        }
        int lane = Math.floorMod(holder.getPos().hashCode(), auram$worldgenLanes.size());
        var processor = auram$worldgenLanes.get(lane);
        return task -> processor.tell(ChunkTaskPriorityQueueSorter.message(holder,
                () -> ParallelWorldgenWork.run(task)));
    }

    @Unique
    private static boolean auram$isParallelStep(ChunkStatus status) {
        return status == ChunkStatus.STRUCTURE_STARTS || status == ChunkStatus.STRUCTURE_REFERENCES
                || status == ChunkStatus.SURFACE || status == ChunkStatus.CARVERS;
    }
}
