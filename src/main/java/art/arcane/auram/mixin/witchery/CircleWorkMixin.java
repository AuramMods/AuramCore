package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.RiteHeartBlockEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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

    @Inject(method = "traceCompletion", at = @At("TAIL"))
    private void auram$recordRite(ServerLevel level, CallbackInfo ci) {
        if (activeRite == null || initiator == null || cancellationPending) return;
        WitcheryProgress.finishedRite(level.getServer().getPlayerList().getPlayer(initiator), activeRite);
    }
}
