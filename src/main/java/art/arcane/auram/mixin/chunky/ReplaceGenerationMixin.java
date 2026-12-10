package art.arcane.auram.mixin.chunky;

import java.util.Map;
import org.popcraft.chunky.GenerationTask;
import org.popcraft.chunky.command.StartCommand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StartCommand.class, remap = false)
abstract class ReplaceGenerationMixin {
    @Redirect(method = "execute", at = @At(value = "INVOKE", target = "Ljava/util/Map;containsKey(Ljava/lang/Object;)Z"))
    private boolean auram$allowReplacement(Map<?, ?> tasks, Object world) {
        // Defer cancellation until the command passes its remaining radius check.
        return false;
    }

    @Redirect(method = "lambda$execute$5", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object auram$replaceTask(Map<Object, Object> tasks, Object world, Object replacement) {
        Object previous = tasks.put(world, replacement);
        if (previous instanceof GenerationTask task) {
            task.stop(true);
        }
        return previous;
    }
}
