package art.arcane.auram.mixin.chunky;

import java.util.Map;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.util.TaskLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = GenerationTask.class, remap = false)
abstract class GenerationCleanupMixin {
    @Redirect(method = "run", at = @At(value = "INVOKE",
            target = "Lorg/popcraft/chunky/util/TaskLoader;saveTask(Lorg/popcraft/chunky/GenerationTask;)V"))
    private void auram$saveCurrentTask(TaskLoader loader, GenerationTask finished) {
        // Serialize the save with replacement of this world's ConcurrentHashMap entry.
        finished.getChunky().getGenerationTasks().computeIfPresent(finished.getSelection().world().getName(), (world, current) -> {
            if (current == finished) {
                loader.saveTask(finished);
            }
            return current;
        });
    }

    @Redirect(method = "run", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;remove(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object auram$removeCurrentTask(Map<?, ?> tasks, Object world) {
        return tasks.remove(world, this) ? this : null;
    }
}
