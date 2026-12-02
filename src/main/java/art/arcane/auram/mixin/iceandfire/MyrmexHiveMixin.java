package art.arcane.auram.mixin.iceandfire;

import art.arcane.auram.compat.iceandfire.HiveEntranceBounds;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.alexthe666.iceandfire.world.gen.WorldGenMyrmexHive", remap = false)
abstract class MyrmexHiveMixin {
    @Inject(method = "generateEntrance", at = @At("HEAD"), cancellable = true)
    private void auram$boundEntrance(LevelAccessor world, RandomSource random, BlockPos start, int size, int height,
                                     Direction heading, CallbackInfo ci,
                                     @Share("entranceBounds") LocalRef<HiveEntranceBounds> bounds) {
        if (world instanceof WorldGenRegion region) {
            var area = HiveEntranceBounds.forRegion(region.getCenter(), ((HiveRegionAccess) region).auram$hiveWriteRadius(), size);
            if (!area.contains(start.getX(), start.getZ())) {
                ci.cancel(); // Before Ice and Fire registers the bottom of an unbuildable entrance.
                return;
            }
            bounds.set(area);
        }
    }

    @ModifyVariable(method = "generateEntrance", argsOnly = true, ordinal = 0, at = @At(value = "INVOKE",
            target = "Lcom/github/alexthe666/iceandfire/world/gen/WorldGenMyrmexHive;generateCircleRespectSky(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;IILnet/minecraft/core/Direction;)V"))
    private Direction auram$turnClimbingEntrance(Direction heading, @Local(ordinal = 1) BlockPos cursor,
                                                 @Share("entranceBounds") LocalRef<HiveEntranceBounds> bounds) {
        var area = bounds.get();
        return area == null ? heading : area.nextDirection(cursor, heading);
    }

    @Inject(method = "generatePath", at = @At("HEAD"), cancellable = true)
    private void auram$boundBranch(LevelAccessor world, RandomSource random, BlockPos start, int length,
                                   Direction heading, int roomChance, CallbackInfo ci) {
        if (world instanceof WorldGenRegion region
                && (!auram$fitsRoom(region, start) || !auram$fitsRoom(region, start.relative(heading, length)))) {
            ci.cancel();
        }
    }

    @Unique
    private static boolean auram$fitsRoom(WorldGenRegion region, BlockPos pos) {
        // A branch runs straight. Its largest room has radius 7, two shell blocks and one jitter block.
        int x = pos.getX();
        int z = pos.getZ();
        return region.hasChunk(SectionPos.blockToSectionCoord(x - 10), SectionPos.blockToSectionCoord(z - 10))
                && region.hasChunk(SectionPos.blockToSectionCoord(x + 10), SectionPos.blockToSectionCoord(z + 10));
    }
}
