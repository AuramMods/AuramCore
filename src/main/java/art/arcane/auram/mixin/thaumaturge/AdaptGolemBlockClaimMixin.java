package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.GolemForeman;
import com.leclowndu93150.thaumaturge.api.golems.tasks.Task;
import com.leclowndu93150.thaumaturge.content.golem.EntityThaumaturgeGolem;
import com.leclowndu93150.thaumaturge.content.golem.ai.BlockTaskGoal;
import com.leclowndu93150.thaumaturge.content.golem.ai.TaskGoal;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockTaskGoal.class, remap = false)
abstract class AdaptGolemBlockClaimMixin extends TaskGoal {
    protected AdaptGolemBlockClaimMixin(EntityThaumaturgeGolem golem) {
        super(golem);
    }

    @WrapOperation(method = "claim", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/golem/ai/BlockTaskGoal;pathEndsNear(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean auram$rememberUnreachableJob(BlockTaskGoal goal, BlockPos pos, Operation<Boolean> original,
                                                 @Local Task task) {
        boolean reachable = original.call(goal, pos);
        if (!reachable) GolemForeman.blockedCandidate(golem, task);
        return reachable;
    }
}
