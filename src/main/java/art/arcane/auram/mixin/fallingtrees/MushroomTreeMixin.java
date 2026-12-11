package art.arcane.auram.mixin.fallingtrees;

import art.arcane.auram.compat.fallingtrees.MushroomFamilies;
import art.arcane.auram.compat.fallingtrees.MushroomCanopy;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import me.adda.enhanced_falling_trees.config.FallingTreesConfig;
import me.adda.enhanced_falling_trees.trees.DefaultTree;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(value = DefaultTree.class, remap = false)
public abstract class MushroomTreeMixin {
    @ModifyReturnValue(method = "baseBlockCheck", at = @At("RETURN"))
    private boolean auram$recognizeStem(boolean matched, BlockState state) {
        return matched || MushroomFamilies.isStem(state.getBlock());
    }

    @ModifyReturnValue(method = "isMatchingLog", at = @At("RETURN"))
    private boolean auram$includeInfestedStem(boolean matched, BlockState candidate, BlockState cut) {
        return matched || MushroomFamilies.isMixedGlobStem(candidate.getBlock(), cut.getBlock());
    }

    @ModifyReturnValue(method = "extraRequiredBlockCheck", at = @At("RETURN"))
    private boolean auram$recognizeCap(boolean matched, BlockState state) {
        return matched || MushroomFamilies.isCap(state.getBlock());
    }

    // The original traversal has already collected the connected stems above the cut.
    @Inject(method = "blockGatheringAlgorithm", cancellable = true, at = @At(value = "INVOKE", target =
            "Lme/adda/enhanced_falling_trees/trees/DefaultTree;gatherLeaves(Lme/adda/enhanced_falling_trees/trees/DefaultTree$TreeStructure;Lnet/minecraft/world/level/LevelAccessor;)Ljava/util/Set;"))
    private void auram$gatherMushroomCap(BlockPos cut, LevelAccessor level, CallbackInfoReturnable<Set<BlockPos>> result,
                                         @Local(ordinal = 0) Set<BlockPos> collected, @Local BlockState stem) {
        if (MushroomFamilies.isStem(stem.getBlock())) {
            MushroomCanopy.addTo(collected, level, stem.getBlock(), FallingTreesConfig.getCommonConfig().limitations.maxLeavesDistance);
            result.setReturnValue(collected);
        }
    }

    // Ordinary trees still seed their canopy search using the mod's original leaf filter.
    @ModifyExpressionValue(method = "initializeLeafSearch", at = @At(value = "INVOKE", target =
            "Lme/adda/enhanced_falling_trees/trees/DefaultTree;extraRequiredBlockCheck(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean auram$ordinaryLeaves(boolean matched, @Local(name = "state") BlockState state) {
        return matched && (!MushroomFamilies.isCap(state.getBlock())
                || FallingTreesConfig.getCommonConfig().filter.leaves.isValid(state.getBlock()));
    }
}
