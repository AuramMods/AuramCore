package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.GolemForeman;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.ai.EntityTaskGoal;
import com.leclowndu93150.thaumaturge.content.golem.ai.TaskGoal;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityTaskGoal.class, remap = false)
abstract class AdaptGolemEntityClaimMixin extends TaskGoal {
    protected AdaptGolemEntityClaimMixin(EntityThaumaturgeGolem golem) {
        super(golem);
    }

    @WrapOperation(method = "claim", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/golem/ai/EntityTaskGoal;pathEndsNear(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$rememberUnreachableJob(EntityTaskGoal goal, Entity entity, Operation<Boolean> original,
                                                 @Local Task task) {
        boolean reachable = original.call(goal, entity);
        if (!reachable) GolemForeman.blockedCandidate(golem, task);
        return reachable;
    }
}
