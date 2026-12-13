package art.arcane.auram.mixin.chunkactivity;

import art.arcane.auram.util.ChunkActivityWindow;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Cancellable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import toni.chunkactivitytracker.data.ChunkActivityMap;

import java.util.concurrent.ConcurrentHashMap;

@Pseudo
@Mixin(targets = "toni.doesittick.DoesItTick", remap = false)
abstract class DoesItTickActivityMixin {
    @ModifyExpressionValue(method = "isTickable", at = @At(value = "INVOKE", target = "Ljava/lang/Boolean;booleanValue()Z"),
            slice = @Slice(from = @At(value = "FIELD", target =
                    "Ltoni/doesittick/DoesItTick;DISABLE_IN_ACTIVE_CHUNKS:Lnet/minecraftforge/common/ForgeConfigSpec$BooleanValue;"),
                    to = @At(value = "INVOKE", target =
                    "Ltoni/chunkactivitytracker/ChunkActivityTracker;getTotalTimeInChunk(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/ChunkPos;)J")))
    private static boolean auram$checkActivity(boolean enabled, Entity entity,
                                               @Cancellable CallbackInfoReturnable<Boolean> result) {
        if (!enabled || !(entity.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || ChunkActivityMap.instances.getClass() != ConcurrentHashMap.class) return enabled;

        // Consult the live dimension table every time. This also runs the tracker's lazy load and initial save.
        ChunkActivityMap map = ChunkActivityMap.getOrCreateChunkMap(level.dimension());
        if (map.getClass() != ChunkActivityMap.class) return true;
        byte activity = ((ChunkActivityWindow.Owner) level).auram$activityNear((ChunkActivityWindow) map,
                entity.chunkPosition(), level.getServer().getTickCount());
        if (activity == ChunkActivityWindow.ACTIVE) result.setReturnValue(true);
        return activity == ChunkActivityWindow.UNKNOWN;
    }
}
