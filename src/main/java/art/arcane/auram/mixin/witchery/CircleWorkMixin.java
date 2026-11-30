package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.RiteHeartBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(value = RiteHeartBlockEntity.class, remap = false)
abstract class CircleWorkMixin {
    @Shadow private ResourceLocation activeRite;
    @Shadow private UUID initiator;
    @Shadow private boolean cancellationPending;

    @WrapOperation(method = "finish", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/block/entity/RiteHeartBlockEntity;finishVampireCure(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/server/level/ServerPlayer;Z)V"))
    private void auram$recordVampireCure(ServerLevel level, BlockPos pos, ServerPlayer victim, boolean legacy, Operation<Void> original) {
        int rank = WitcheryProgress.vampireRank(victim);
        original.call(level, pos, victim, legacy);
        if (initiator != null && rank > 0 && WitcheryProgress.vampireRank(victim) == 0) {
            WitcheryProgress.curedVampire(level.getServer().getPlayerList().getPlayer(initiator));
        }
    }

    @Inject(method = "traceCompletion", at = @At("TAIL"))
    private void auram$recordRite(ServerLevel level, CallbackInfo ci) {
        if (activeRite == null || initiator == null || cancellationPending) return;
        WitcheryProgress.finishedRite(level.getServer().getPlayerList().getPlayer(initiator), activeRite);
    }
}
