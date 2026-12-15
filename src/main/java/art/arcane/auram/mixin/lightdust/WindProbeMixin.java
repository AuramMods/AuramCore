package art.arcane.auram.mixin.lightdust;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.lightdust.client.environment.GlobalWindGrid", remap = false)
abstract class WindProbeMixin {
    @Unique private static final long[] auram$air = new long[64 * 16 * 16];

    @Inject(method = "tick", at = @At("HEAD"))
    private static void auram$resetProbes(CallbackInfo callback) {
        Arrays.fill(auram$air, 0L);
    }

    @Redirect(method = "probeSpace", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;"
            + "m_8055_(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"), require = 0)
    private static BlockState auram$reuseAir(Level level, BlockPos pos) {
        int index = (pos.getX() & 63) | ((pos.getY() & 15) << 6) | ((pos.getZ() & 15) << 10);
        long key = pos.asLong();
        BlockState air = Blocks.AIR.defaultBlockState();
        if (key != 0L && auram$air[index] == key) return air;
        BlockState state = level.getBlockState(pos);
        if (state == air) auram$air[index] = key;
        return state;
    }
}
