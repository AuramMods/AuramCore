package art.arcane.auram.mixin.thaumaturge;

import art.arcane.auram.compat.thaumcraft.ThaumcraftGameplayXp;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.research.pool.AspectPools;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AspectPools.class, remap = false)
abstract class AdaptScanAspectXpMixin {
    @WrapOperation(method = "grantAll", at = @At(value = "INVOKE",
            target = "Lcom/leclowndu93150/thaumaturge/content/research/pool/AspectPools;grant(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/Holder;I)I"))
    private static int auram$countGrantedAspects(ServerPlayer player, Holder<IAspect> aspect, int points,
                                                 Operation<Integer> original) {
        int granted = original.call(player, aspect, points);
        ThaumcraftGameplayXp.aspectGranted(player, granted);
        return granted;
    }
}
