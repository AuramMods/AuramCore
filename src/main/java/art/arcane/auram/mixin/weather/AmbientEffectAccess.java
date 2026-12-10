package art.arcane.auram.mixin.weather;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "org.orecruncher.dsurround.effects.IEffectSystem", remap = false)
public interface AmbientEffectAccess {
    @Invoker("blockScan") void auram$enter(Level world, BlockState state, BlockPos pos);
    @Invoker("blockUnscan") void auram$leave(Level world, BlockState state, BlockPos pos);
}
