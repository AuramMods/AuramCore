package art.arcane.auram.mixin.projecte.condenser;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.compat.projecte.ThermalCondenser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moze_intel.projecte.api.block_entity.BaseEmcBlockEntity;
import moze_intel.projecte.api.capabilities.block_entity.IEmcStorage.EmcAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.math.BigDecimal;
import java.math.BigInteger;

@Mixin(value = BaseEmcBlockEntity.class, remap = false)
abstract class CondenserTransferMixin {
    @WrapOperation(method = "insertEmc", at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/api/block_entity/BaseEmcBlockEntity;forceInsertEmc(JLmoze_intel/projecte/api/capabilities/block_entity/IEmcStorage$EmcAction;)J"))
    private long auram$taxTransfer(BaseEmcBlockEntity machine, long offered, EmcAction action, Operation<Long> original) {
        if (!(machine instanceof ThermalCondenser condenser)) return original.call(machine, offered, action);
        var intake = condenser.auram$condenserIntake();
        BigDecimal yield = BigDecimal.valueOf(AuramConfig.SERVER.condenserYield.get());
        long room = machine.getNeededEmc();
        long accepted = intake.acceptedGross(offered, room, yield);
        if (accepted == 0) return 0;
        var credit = intake.quote(BigInteger.valueOf(accepted), room, yield);
        if (action.execute()) {
            original.call(machine, credit.net(), action);
            intake.commit(credit);
        }
        return accepted;
    }
}
