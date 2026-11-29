package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.GolemForeman;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.ai.TaskGoal;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TaskGoal.class, remap = false)
abstract class AdaptGolemTaskMixin {
    @Shadow @Final protected EntityThaumaturgeGolem golem;
    @Shadow private int steps;

    @Inject(method = "take", at = @At("HEAD"))
    private void auram$clearOldBlockerOnClaim(Task task, CallbackInfo callback) {
        GolemForeman.completed(golem);
    }

    @Inject(method = "walk", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/golem/ai/TaskGoal;detour(Lcom/leclowndu93150/thaumaturge/api/golems/tasks/Task;)V"))
    private void auram$recordBlockedApproach(Task task, CallbackInfo callback) {
        var path = golem.getNavigation().getPath();
        if (steps > 5 && (path == null || path.isDone() || !path.canReach())) GolemForeman.blocked(golem, task, true);
    }

    @Inject(method = "work", at = @At("RETURN"))
    private void auram$recordBlockedWork(ServerLevel level, Task task, CallbackInfo callback) {
        GolemForeman.arrived(golem, task);
        if (task.isCompleted()) GolemForeman.completed(golem);
        else GolemForeman.blocked(golem, task, false);
    }
}
