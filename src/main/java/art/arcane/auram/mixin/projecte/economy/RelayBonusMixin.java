package art.arcane.auram.mixin.projecte.economy;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.emc.EmcEconomy;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moze_intel.projecte.gameObjs.block_entities.RelayMK1BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Relay bonus per collector pulse (0.05 / 0.15 / 0.5 stock EMC) in internal units. */
@Mixin(value = RelayMK1BlockEntity.class, remap = false)
abstract class RelayBonusMixin {
    @WrapOperation(method = "addBonus", at = @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/block_entities/RelayMK1BlockEntity;getBonusToAdd()D"))
    private double auram$scaledBonus(RelayMK1BlockEntity relay, Operation<Double> original) {
        return original.call(relay) * EmcEconomy.tie() * EmcEconomy.multiplier(() -> AuramConfig.SERVER.relayMultiplier.get());
    }
}
