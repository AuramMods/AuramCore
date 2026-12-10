package art.arcane.auram.mixin.projecte.condenser;

import art.arcane.auram.compat.projecte.ThermalCondenser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moze_intel.projecte.api.block_entity.BaseEmcBlockEntity;
import moze_intel.projecte.api.capabilities.block_entity.IEmcStorage.EmcAction;
import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.math.BigInteger;

@Mixin(value = BaseEmcBlockEntity.class, remap = false)
abstract class CondenserTransferMixin {
    @WrapOperation(method = "insertEmc", at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/api/block_entity/BaseEmcBlockEntity;forceInsertEmc(JLmoze_intel/projecte/api/capabilities/block_entity/IEmcStorage$EmcAction;)J"))
    private long auram$taxTransfer(BaseEmcBlockEntity machine, long offered, EmcAction action, Operation<Long> original) {
        if (!(machine instanceof ThermalCondenser condenser)) return original.call(machine, offered, action);
        var heat = condenser.auram$machineHeat();
        if (heat.thermals().overheated()) return 0;
        var intake = condenser.auram$condenserIntake();
        var yield = condenser.auram$condenserYield();
        long room = machine.getNeededEmc();
        long accepted = intake.acceptedGross(offered, room, yield);
        if (accepted == 0) return 0;
        if (action.execute()) {
            var gross = BigInteger.valueOf(accepted);
            var credit = intake.quote(gross, room, yield);
            var block = (CondenserBlockEntity) machine;
            if (block.getLevel() != null) heat.beginTick(block, block.getLevel().getGameTime());
            original.call(machine, credit.net(), action);
            intake.commit(credit);
            condenser.auram$heatFromIntake(gross);
            heat.updateEffects(block);
        }
        return accepted;
    }
}
