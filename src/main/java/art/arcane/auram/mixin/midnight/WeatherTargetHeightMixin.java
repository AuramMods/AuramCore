package art.arcane.auram.mixin.midnight;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Keep the height lookup for speculative rift and lightning targets on ready chunks. */
@Pseudo
@Mixin(targets = "com.crypticmushroom.minecraft.midnight.Midnight", remap = false)
public abstract class WeatherTargetHeightMixin {
    @WrapOperation(
            method = "findLightningTargetAround(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;m_5452_(Lnet/minecraft/world/level/levelgen/Heightmap$Types;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/BlockPos;", remap = false)
    )
    private BlockPos auram$readReadyTargetHeight(ServerLevel level, Heightmap.Types type, BlockPos pos,
                                                 Operation<BlockPos> original) {
        int x = pos.getX();
        int z = pos.getZ();
        if (x < -Level.MAX_LEVEL_SIZE || x >= Level.MAX_LEVEL_SIZE
                || z < -Level.MAX_LEVEL_SIZE || z >= Level.MAX_LEVEL_SIZE) {
            return original.call(level, type, pos);
        }

        // The usual height lookup can ask for FULL even when the holder is still promoting.
        // Use the same minimum-height fallback that Level uses for a missing column.
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        int y = chunk == null ? level.getMinBuildHeight() : chunk.getHeight(type, x & 15, z & 15) + 1;
        return new BlockPos(x, y, z);
    }
}
