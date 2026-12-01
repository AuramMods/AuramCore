package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.AristocratProgress;
import art.arcane.auram.origin.AristocratTools;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayerGameMode.class)
abstract class OriginGameModeMixin {
    @Shadow @Final protected ServerPlayer player;
    @Shadow protected ServerLevel level;

    @Inject(method = "changeGameModeForPlayer", at = @At("HEAD"), cancellable = true)
    private void auram$lockAdventure(GameType mode, CallbackInfoReturnable<Boolean> result) {
        var required = AristocratProgress.requiredMode(player);
        if (required != null && mode != required) result.setReturnValue(false);
    }

    @ModifyVariable(method = "setGameModeForPlayer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private GameType auram$restoreAdventure(GameType mode) {
        var required = AristocratProgress.requiredMode(player);
        return required == null ? mode : required;
    }

    @Inject(method = "destroyBlock", at = @At("HEAD"), cancellable = true)
    private void auram$requireHarvestTool(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        if (!AristocratProgress.hybrid(player)) return;
        var state = level.getBlockState(pos);
        if (!AristocratTools.canBreak(player.getMainHandItem(), state, AristocratTools.matching(state))) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("auram.aristocrat.tool.required"), true);
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level, pos));
            result.setReturnValue(false);
        }
    }

    @WrapOperation(method = "destroyBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayerGameMode;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"))
    private boolean auram$countHarvest(ServerPlayerGameMode mode, BlockPos pos, boolean harvest, Operation<Boolean> remove) {
        var before = level.getBlockState(pos);
        boolean hadHybridBlock = !before.isAir() && AristocratProgress.hybrid(player);
        boolean peyote = AristocratProgress.maturePeyote(before);
        boolean removed = remove.call(mode, pos, harvest);
        if (removed) {
            if (hadHybridBlock) AristocratProgress.manualEdits(player, 0, 1);
            if (peyote) AristocratProgress.prove(player, "PeyoteHarvested");
        }
        return removed;
    }
}
