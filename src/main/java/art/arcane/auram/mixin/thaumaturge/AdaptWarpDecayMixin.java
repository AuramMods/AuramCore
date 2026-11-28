package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftAdaptations;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.warp.WarpEvents;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WarpEvents.class, remap = false)
abstract class AdaptWarpDecayMixin {
    @WrapOperation(method = "checkWarpEvent", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lcom/leclowndu93150/thaumaturge/content/warp/WarpManager;addWarp(Lnet/minecraft/server/level/ServerPlayer;ILcom/leclowndu93150/thaumaturge/api/warp/WarpType;)V"))
    private static void auram$accelerateTemporaryDecay(ServerPlayer player, int amount, WarpType type,
                                                        Operation<Void> original) {
        original.call(player, type == WarpType.TEMPORARY ? ThaumcraftAdaptations.temporaryDecay(player, amount) : amount, type);
    }
}
