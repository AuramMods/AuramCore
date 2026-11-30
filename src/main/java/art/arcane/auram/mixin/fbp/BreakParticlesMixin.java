package art.arcane.auram.mixin.fbp;

import art.arcane.auram.client.particles.BlockBreakParticleBudget;
import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import hantonik.fbp.particle.FBPTerrainParticle;
import hantonik.fbp.util.FBPConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ParticleEngine.class, priority = 1500)
abstract class BreakParticlesMixin {
    @Shadow protected ClientLevel level;

    @Shadow public abstract void add(Particle particle);

    @TargetHandler(mixin = "hantonik.fbp.mixin.MixinParticleEngine", name = "destroy")
    @WrapOperation(method = "@MixinSquared:Handler", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/phys/shapes/VoxelShape;forAllBoxes(Lnet/minecraft/world/phys/shapes/Shapes$DoubleLineConsumer;)V"))
    private void auram$limitFancyBreakDebris(VoxelShape shape, Shapes.DoubleLineConsumer emitBox,
                                             Operation<Void> forAllBoxes, @Local(argsOnly = true) BlockPos pos,
                                             @Local(argsOnly = true) BlockState state, @Local TextureAtlasSprite sprite,
                                             @Local int particlesPerAxis) {
        boolean sampled = BlockBreakParticleBudget.emitCapped(shape, particlesPerAxis, FBPConstants.RANDOM,
                (x, y, z) -> add(new FBPTerrainParticle(level, pos.getX() + x, pos.getY() + y, pos.getZ() + z,
                        x - 0.5, -0.001, z - 0.5, FBPConstants.RANDOM.nextFloat(0.75F, 1.0F),
                        1.0F, 1.0F, 1.0F, pos, state, null, sprite)));
        if (!sampled) {
            forAllBoxes.call(shape, emitBox);
        }
    }
}
