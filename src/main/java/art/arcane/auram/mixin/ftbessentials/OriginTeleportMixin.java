package art.arcane.auram.mixin.ftbessentials;

import art.arcane.auram.origin.OriginHome;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TeleportPos.class, remap = false)
abstract class OriginTeleportMixin {
    @Shadow public abstract ResourceKey<Level> getDimension();

    @Inject(method = "teleport", at = @At("HEAD"), cancellable = true)
    private void auram$rejectLockedRealm(ServerPlayer player, CallbackInfoReturnable<TeleportPos.TeleportResult> result) {
        if (OriginHome.lockedOut(player, getDimension())) {
            result.setReturnValue(TeleportPos.TeleportResult.failed(Component.translatable("auram.origin.travel_locked")));
        }
    }
}
