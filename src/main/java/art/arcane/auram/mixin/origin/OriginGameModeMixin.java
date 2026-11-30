package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.OriginStart;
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

    @Inject(method = "changeGameModeForPlayer", at = @At("HEAD"), cancellable = true)
    private void auram$lockAdventure(GameType mode, CallbackInfoReturnable<Boolean> result) {
        if (mode != GameType.ADVENTURE && OriginStart.adventureLocked(player)) result.setReturnValue(false);
    }

    @ModifyVariable(method = "setGameModeForPlayer", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private GameType auram$restoreAdventure(GameType mode) {
        return OriginStart.adventureLocked(player) ? GameType.ADVENTURE : mode;
    }
}
