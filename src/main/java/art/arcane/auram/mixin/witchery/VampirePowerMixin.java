package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.vampirism.VampireAbilities;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VampireAbilities.class, remap = false)
abstract class VampirePowerMixin {
    @WrapOperation(method = {"mesmerize", "accelerate"}, at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/vampirism/Vampirism;drawBlood(Lnet/minecraft/server/level/ServerPlayer;I)Z"))
    private static boolean auram$savePowerBlood(ServerPlayer player, int stock, Operation<Boolean> original) {
        boolean paid = original.call(player, WitcheryAdaptations.reduced(player, WitcheryAdaptations.Perk.VAMPIRE, stock));
        if (paid) WitcheryProgress.usedVampirePower(player);
        return paid;
    }
}
