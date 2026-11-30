package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.BrazierBlockEntity;
import art.arcane.witchery.crafting.BrazierRecipe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BrazierBlockEntity.class, remap = false)
abstract class BrazierWorkMixin {
    @WrapOperation(method = "burn", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/crafting/BrazierRecipe;finish(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)V"))
    private void auram$recordCompletedBurn(BrazierRecipe recipe, ServerLevel level, BlockPos pos, Operation<Void> original) {
        original.call(recipe, level, pos);
        switch (recipe) {
            case SPECTRE, BANSHEE, POLTERGEIST -> { }
            default -> WitcheryProgress.finishedBrazier((BrazierBlockEntity) (Object) this, recipe.name());
        }
    }

    @Inject(method = "clearOfferings", at = @At("HEAD"))
    private void auram$releaseBrazierOperator(CallbackInfo ci) {
        WitcheryProgress.setOperator((BrazierBlockEntity) (Object) this, null);
    }
}
