package art.arcane.auram.mixin.lantern;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.rilith.swinginglanterns.client.util.ClientLanternChainHelper;
import dev.rilith.swinginglanterns.util.LanternChainHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.world.WorldSlice", remap = false)
abstract class WorldSliceMixin {
    // Swinging Lanterns selects this intermediary name only. Forge's position getter delegates to xyz.
    @ModifyReturnValue(method = "method_8320", at = @At("RETURN"), require = 0)
    private BlockState auram$lanternAtPosition(BlockState state, BlockPos pos) {
        if (!ClientLanternChainHelper.mayChangeInTerrain(state)) return state;
        BlockState free = ClientLanternChainHelper.freeChainTerrainState(pos.getX(), pos.getY(), pos.getZ(), state);
        if (free != null) return free;
        return LanternChainHelper.isVerticalChain(state)
                && ClientLanternChainHelper.shouldHideChain((BlockGetter) (Object) this, pos, state)
                ? ClientLanternChainHelper.hiddenChainTerrainState(state) : state;
    }

    @ModifyReturnValue(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
    private BlockState auram$lanternAtCoordinates(BlockState state, int x, int y, int z) {
        if (!ClientLanternChainHelper.mayChangeInTerrain(state)) return state;
        BlockState free = ClientLanternChainHelper.freeChainTerrainState(x, y, z, state);
        if (free != null) return free;
        return LanternChainHelper.isVerticalChain(state)
                && ClientLanternChainHelper.shouldHideChain((BlockGetter) (Object) this, x, y, z, state)
                ? ClientLanternChainHelper.hiddenChainTerrainState(state) : state;
    }
}
