package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.infusion.InfusionEnergy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InfusionEnergy.class, remap = false)
abstract class InfusionWorkMixin {
    @WrapOperation(method = {"spend", "spendHandCharge"}, at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/infusion/InfusionEnergy;debit(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/nbt/CompoundTag;I)V"))
    private static void auram$saveInfusionCharge(ServerPlayer player, CompoundTag infusion, int stock, Operation<Void> original) {
        original.call(player, infusion, WitcheryAdaptations.reduced(player, WitcheryAdaptations.Perk.HAND, stock));
        if (stock > 0) WitcheryProgress.spentInfusion(player);
    }
}
