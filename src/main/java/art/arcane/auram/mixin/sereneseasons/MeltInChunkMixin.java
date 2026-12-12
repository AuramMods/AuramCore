package art.arcane.auram.mixin.sereneseasons;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "sereneseasons.season.RandomUpdateHandler", remap = false)
abstract class MeltInChunkMixin {
    @Inject(method = "meltInChunk", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/server/level/ServerLevel;getBiome(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/core/Holder;"),
            cancellable = true, require = 1)
    private static void auram$skipDryColumn(CallbackInfo ci, @Local(ordinal = 0) BlockState aboveGround,
                                            @Local(ordinal = 1) BlockState ground) {
        if (aboveGround.getBlock() != Blocks.SNOW && ground.getBlock() != Blocks.ICE) ci.cancel();
    }
}
