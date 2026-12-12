package art.arcane.auram.mixin.smartparticles;

import com.bawnorton.mixinsquared.TargetHandler;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ParticleEngine.class, priority = 1500)
abstract class SelectionHeapMixin {
    @Shadow @Final private Map<ParticleRenderType, Queue<Particle>> particles;

    @TargetHandler(mixin = "sp.mixin.ParticleManagerMixin", name = "smartparticles$enforceParticleLimit")
    @ModifyExpressionValue(method = "@MixinSquared:Handler", at = @At(value = "INVOKE",
            target = "Ljava/lang/Math;max(II)I"), remap = false, require = 1)
    private int auram$boundSelectionHeap(int limit) {
        long total = 0;
        for (Queue<Particle> queue : particles.values()) {
            total += queue.size();
            if (total >= limit) return limit;
        }
        return (int) total;
    }
}
