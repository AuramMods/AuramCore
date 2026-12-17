package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.chronos.NavigationCensus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WalkNodeEvaluator.class)
abstract class ChronosWalk {
    @Inject(method = "getBlockPathType(Lnet/minecraft/world/level/BlockGetter;IIILnet/minecraft/world/entity/Mob;)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;", at = @At("HEAD"))
    private void auram$startType(CallbackInfoReturnable<BlockPathTypes> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.beginType();
    }

    @Inject(method = "getBlockPathType(Lnet/minecraft/world/level/BlockGetter;IIILnet/minecraft/world/entity/Mob;)Lnet/minecraft/world/level/pathfinder/BlockPathTypes;", at = @At("RETURN"))
    private void auram$endType(CallbackInfoReturnable<BlockPathTypes> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.endType();
    }

    @Inject(method = "getFloorLevel(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)D", at = @At("HEAD"))
    private static void auram$startFloor(CallbackInfoReturnable<Double> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.beginFloor();
    }

    @Inject(method = "getFloorLevel(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)D", at = @At("RETURN"))
    private static void auram$endFloor(CallbackInfoReturnable<Double> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.endFloor();
    }

    @Inject(method = "checkNeighbourBlocks", at = @At("HEAD"))
    private static void auram$startHazard(BlockGetter region, BlockPos.MutableBlockPos pos, BlockPathTypes initial,
                                          CallbackInfoReturnable<BlockPathTypes> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.beginHazard(pos);
    }

    @Inject(method = "checkNeighbourBlocks", at = @At("RETURN"))
    private static void auram$endHazard(CallbackInfoReturnable<BlockPathTypes> callback) {
        var request = NavigationCensus.active();
        if (request != null) request.endHazard();
    }
}
