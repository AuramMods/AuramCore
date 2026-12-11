package art.arcane.auram.mixin.midnight;

import art.arcane.auram.world.LadderMembership;
import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 1500)
abstract class LadderStateMixin {
    @TargetHandler(mixin = "com.crypticmushroom.minecraft.midnight.coremod.mixin.BlockBehaviourBlockStateBaseMixin",
            name = "checkForMidnightLadders")
    @WrapOperation(method = "@MixinSquared:Handler", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase;is(Lnet/minecraft/tags/TagKey;)Z"))
    private boolean auram$cachedLadder(BlockBehaviour.BlockStateBase state, TagKey<Block> tag,
                                      Operation<Boolean> original) {
        if (state.getClass() == BlockState.class) {
            var holder = state.getBlock().builtInRegistryHolder();
            if (holder.getClass() == Holder.Reference.class) return ((LadderMembership) holder).auram$isMidnightLadder(tag);
        }
        return original.call(state, tag);
    }
}
