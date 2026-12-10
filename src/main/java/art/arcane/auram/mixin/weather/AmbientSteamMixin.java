package art.arcane.auram.mixin.weather;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.effects.systems.SteamEffectSystem", remap = false)
abstract class AmbientSteamMixin {
    // Upstream tests air-above && tagged-producer && nearby-heat. Defer the world
    // lookup until the mod's own tag library (including its custom tags) accepts the block.
    @Redirect(method = "canSteamSpawn", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState auram$deferAirCheck(Level level, BlockPos above) {
        return Blocks.AIR.defaultBlockState();
    }

    @ModifyExpressionValue(method = "canSteamSpawn", at = @At(value = "INVOKE",
            target = "Lorg/orecruncher/dsurround/config/libraries/ITagLibrary;is(Lnet/minecraft/tags/TagKey;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean auram$producerHasAirAbove(boolean producer, Level level, BlockState state, BlockPos pos) {
        return producer && level.getBlockState(pos.above()).isAir();
    }
}
