package art.arcane.auram.mixin.fbp;

import codechicken.multipart.block.BlockMultipart;
import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import hantonik.fbp.config.FBPConfig;
import hantonik.fbp.util.BlacklistMode;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * CB Multipart blocks have no block model, so FBP's fancy break and crack particles use the
 * missing texture. FBP cancels vanilla before Forge asks the block for its own effects; the
 * vanilla mode lets CB draw each part's particles with its real sprite.
 */
@Mixin(value = ParticleEngine.class, priority = 1500)
abstract class MultipartParticlesMixin {
    @TargetHandler(mixin = "hantonik.fbp.mixin.MixinParticleEngine", name = "destroy")
    @WrapOperation(method = "@MixinSquared:Handler", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lhantonik/fbp/config/FBPConfig;getBlockParticlesMode(Lnet/minecraft/world/level/block/Block;)Lhantonik/fbp/util/BlacklistMode;"))
    private BlacklistMode auram$vanillaMultipartDestroy(FBPConfig config, Block block, Operation<BlacklistMode> mode) {
        return block instanceof BlockMultipart ? BlacklistMode.VANILLA : mode.call(config, block);
    }

    @TargetHandler(mixin = "hantonik.fbp.mixin.MixinParticleEngine", name = "crack")
    @WrapOperation(method = "@MixinSquared:Handler", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lhantonik/fbp/config/FBPConfig;getBlockParticlesMode(Lnet/minecraft/world/level/block/Block;)Lhantonik/fbp/util/BlacklistMode;"))
    private BlacklistMode auram$vanillaMultipartCrack(FBPConfig config, Block block, Operation<BlacklistMode> mode) {
        return block instanceof BlockMultipart ? BlacklistMode.VANILLA : mode.call(config, block);
    }
}
