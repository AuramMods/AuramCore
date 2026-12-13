package art.arcane.auram.mixin.soundphysics;

import art.arcane.auram.client.soundphysics.DirectSoundBatch;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.redsmods.sound_physics_perfected.config.Config;
import com.redsmods.sound_physics_perfected.storageclasses.RayHitData;
import com.redsmods.sound_physics_perfected.storageclasses.SoundData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Pseudo
@Mixin(targets = "com.redsmods.sound_physics_perfected.RaycastingHelper", remap = false)
abstract class DirectSoundPathsMixin {
    private static final String OWNER = "Lcom/redsmods/sound_physics_perfected/RaycastingHelper;";
    private static final String RAY = "(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;Ljava/util/Queue;Ljava/util/Queue;Ljava/util/Queue;DLnet/minecraft/world/phys/Vec3;I)V";

    @Shadow @Final private static ConcurrentHashMap<SoundData, List<RayHitData>> redRaysToTarget;
    @Shadow @Final private static ConcurrentHashMap<SoundData, List<RayHitData>> rayHitsByEntity;
    @Shadow @Final private static AtomicBoolean isRaytracing;
    @Unique private static WeakReference<Level> auram$batchLevel;
    @Shadow private static void castRedRay(Level w, Player p, Vec3 eye, Queue<SoundData> sounds, Queue<?> ticks,
            Queue<?> permeated, double distance, Vec3 direction, int bounce) { throw new AssertionError(); }
    @Shadow private static void castGreenRay(Level w, Player p, Vec3 eye, Queue<SoundData> sounds, Queue<?> ticks,
            Queue<?> permeated, double distance, Vec3 direction, int bounce) { throw new AssertionError(); }

    @WrapOperation(method = "processRaysWithAveraging", at = @At(value = "INVOKE", target = OWNER +
            "createRayTasks(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/phys/Vec3;Ljava/util/List;Ljava/util/Queue;Ljava/util/Queue;Ljava/util/Queue;D)Ljava/util/List;"), require = 1)
    private static List<CompletableFuture<Void>> auram$preparePaths(Level world, Player player, Vec3 eye, List<Vec3> directions,
            Queue<SoundData> sounds, Queue<?> ticks, Queue<?> permeated, double maxDistance, Operation<List<CompletableFuture<Void>>> original) {
        var client = Minecraft.getInstance();
        if (client.isSameThread() && client.level == world && !directions.isEmpty()) {
            auram$batchLevel = new WeakReference<>(world);
            var batch = new DirectSoundBatch(sounds);
            // Run the mod's own thresholds, clipping, attenuation and tickable-sound lookup once.
            // The placeholder direction is replaced separately for each worker ray.
            try {
                if (Config.getInstance().permeation) {
                    castRedRay(world, player, eye, batch, ticks, permeated, 0.0, Vec3.ZERO, -1);
                    batch.prepareOutputs(redRaysToTarget);
                } else {
                    castGreenRay(world, player, eye, batch, ticks, permeated, 0.0, Vec3.ZERO, -1);
                    batch.prepareOutputs(rayHitsByEntity);
                }
                sounds = batch;
            } catch (RuntimeException sampleFailure) {
                // Let the original worker future handle a failing sound or collision provider.
                // Throwing here would strand isRaytracing before its futures are assigned.
            }
        }
        return original.call(world, player, eye, directions, sounds, ticks, permeated, maxDistance);
    }

    @Redirect(method = "castRedRay", at = @At(value = "FIELD", target = OWNER + "redRaysToTarget:Ljava/util/concurrent/ConcurrentHashMap;"), require = 3)
    private static ConcurrentHashMap<SoundData, List<RayHitData>> auram$redHits(Level world, Player player, Vec3 pos,
            Queue<SoundData> sounds, Queue<?> ticks, Queue<?> permeated, double distance, Vec3 direction, int bounce) {
        return bounce == -1 && sounds instanceof DirectSoundBatch batch ? batch.samples() : redRaysToTarget;
    }

    @Redirect(method = "castGreenRay", at = @At(value = "FIELD", target = OWNER + "rayHitsByEntity:Ljava/util/concurrent/ConcurrentHashMap;"), require = 4)
    private static ConcurrentHashMap<SoundData, List<RayHitData>> auram$greenHits(Level world, Player player, Vec3 pos,
            Queue<SoundData> sounds, Queue<?> ticks, Queue<?> permeated, double distance, Vec3 direction, int bounce) {
        return bounce == -1 && sounds instanceof DirectSoundBatch batch ? batch.samples() : rayHitsByEntity;
    }

    @WrapOperation(method = "castBouncingRay", at = {
            @At(value = "INVOKE", target = OWNER + "castRedRay" + RAY, ordinal = 0),
            @At(value = "INVOKE", target = OWNER + "castGreenRay" + RAY, ordinal = 0)}, require = 2)
    private static void auram$directHits(Level world, Player player, Vec3 pos, Queue<SoundData> sounds, Queue<?> ticks,
            Queue<?> permeated, double distance, Vec3 direction, int bounce, Operation<Void> original) {
        if (sounds instanceof DirectSoundBatch batch) batch.addDirection(direction);
        else original.call(world, player, pos, sounds, ticks, permeated, distance, direction, bounce);
    }

    @ModifyReturnValue(method = "processRaysWithAveraging", at = @At("RETURN"))
    private static int auram$discardDepartedWorld(int status, Level world) {
        if (status == 0 && auram$batchLevel != null) {
            var origin = auram$batchLevel.get();
            auram$batchLevel = null;
            if (origin != world) {
                // All workers have finished. Drop the old level's hits before playback sees them.
                redRaysToTarget.clear();
                rayHitsByEntity.clear();
                isRaytracing.set(false);
                return -1;
            }
        }
        return status;
    }
}
