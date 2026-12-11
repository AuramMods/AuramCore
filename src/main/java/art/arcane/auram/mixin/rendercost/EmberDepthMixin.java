package art.arcane.auram.mixin.rendercost;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.rekindled.embers.ConfigManager;
import com.rekindled.embers.EmbersClientEvents;
import com.rekindled.embers.render.EmbersRenderTypes;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.Queue;

@Pseudo
@Mixin(value = EmbersClientEvents.class, remap = false)
abstract class EmberDepthMixin {
    @ModifyExpressionValue(method = "onWorldRender", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/Minecraft;useFancyGraphics()Z"))
    private static boolean auram$needsDepth(boolean fancy) {
        if (!fancy || ConfigManager.RENDER_FALLBACK.get()) return false;
        Minecraft client = Minecraft.getInstance();
        Map<ParticleRenderType, Queue<Particle>> queues = ((ParticleQueues) client.particleEngine).auram$particles();
        return needed(queues, EmbersRenderTypes.PARTICLE_SHEET_ADDITIVE)
                || needed(queues, EmbersRenderTypes.PARTICLE_SHEET_EMBER_ROUGH)
                || needed(queues, EmbersRenderTypes.PARTICLE_SHEET_EMBER)
                || needed(queues, EmbersRenderTypes.PARTICLE_SHEET_ADDITIVE_XRAY)
                || needed(queues, EmbersRenderTypes.PARTICLE_SHEET_TRANSLUCENT_NODEPTH)
                || (client.options.graphicsMode().get() == GraphicsStatus.FABULOUS
                && needed(queues, EmbersRenderTypes.PARTICLE_SHEET_EMBER_HARD));
    }

    private static boolean needed(Map<ParticleRenderType, Queue<Particle>> queues, ParticleRenderType type) {
        Queue<Particle> queue = queues.get(type);
        // Forge can still call begin() on an empty queue. Its shader needs an initialized sampler.
        return queue != null && (!queue.isEmpty() || EmbersClientEvents.depthBuffer == null);
    }
}
