package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.util.SynchronizedProgressListener;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.server.level.progress.ChunkProgressListenerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
public abstract class WorldgenProgressListenerMixin {
    @WrapOperation(method = "loadLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/level/progress/ChunkProgressListenerFactory;create(I)Lnet/minecraft/server/level/progress/ChunkProgressListener;"))
    private ChunkProgressListener auram$synchronizeProgress(ChunkProgressListenerFactory factory, int radius,
                                                             Operation<ChunkProgressListener> original) {
        return new SynchronizedProgressListener(original.call(factory, radius));
    }
}
