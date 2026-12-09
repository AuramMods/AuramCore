package art.arcane.auram.mixin.projecte.condenser;

import art.arcane.auram.AuramConfig;
import art.arcane.auram.compat.projecte.ThermalCondenser;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import moze_intel.projecte.api.capabilities.block_entity.IEmcStorage.EmcAction;
import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import moze_intel.projecte.gameObjs.block_entities.CondenserMK2BlockEntity;
import moze_intel.projecte.utils.EMCHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.math.BigDecimal;
import java.math.BigInteger;

@Mixin(value = {CondenserBlockEntity.class, CondenserMK2BlockEntity.class}, remap = false)
abstract class CondenserBurnMixin {
    @WrapOperation(method = "condense", at = @At(value = "INVOKE", target =
            "Lnet/minecraftforge/items/ItemStackHandler;getStackInSlot(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack auram$admitBurn(ItemStackHandler handler, int slot, Operation<ItemStack> original,
                                    @Share("consideredBurn") LocalBooleanRef considered,
                                    @Share("grossBurn") LocalRef<BigInteger> grossBurn) {
        var machine = (CondenserBlockEntity) (Object) this;
        var thermal = (ThermalCondenser) machine;
        if (considered.get() || thermal.auram$condenserThermals().overheated()) return ItemStack.EMPTY;
        ItemStack stack = original.call(handler, slot);
        boolean batch = machine instanceof CondenserMK2BlockEntity;
        if (stack.isEmpty() || (!batch && machine.isStackEqualToLock(stack))) return ItemStack.EMPTY;

        long buy = EMCHelper.getEmcValue(stack);
        long sell = Math.min(buy, EMCHelper.getEmcSellValue(buy));
        if (sell <= 0) return ItemStack.EMPTY;
        BigInteger gross = BigInteger.valueOf(sell).multiply(BigInteger.valueOf(batch ? stack.getCount() : 1));
        long room = machine.getNeededEmc();
        BigDecimal yield = BigDecimal.valueOf(AuramConfig.SERVER.condenserYield.get());
        if (thermal.auram$condenserIntake().quote(gross, room, yield) == null) return ItemStack.EMPTY;
        considered.set(true);
        if (!thermal.auram$condenserThermals().tryBurn()) return ItemStack.EMPTY;
        grossBurn.set(gross);
        return stack;
    }

    @WrapOperation(method = "condense", at = {
            @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/block_entities/CondenserBlockEntity;forceInsertEmc(JLmoze_intel/projecte/api/capabilities/block_entity/IEmcStorage$EmcAction;)J"),
            @At(value = "INVOKE", target = "Lmoze_intel/projecte/gameObjs/block_entities/CondenserMK2BlockEntity;forceInsertEmc(JLmoze_intel/projecte/api/capabilities/block_entity/IEmcStorage$EmcAction;)J")
    })
    private long auram$creditBurn(@Coerce Object receiver, long nativeCredit, EmcAction action,
                                  Operation<Long> original, @Share("grossBurn") LocalRef<BigInteger> grossBurn) {
        var machine = (CondenserBlockEntity) receiver;
        var thermal = (ThermalCondenser) machine;
        var intake = thermal.auram$condenserIntake();
        var gross = grossBurn.get();
        var yield = BigDecimal.valueOf(AuramConfig.SERVER.condenserYield.get());
        var credit = intake.quote(gross, machine.getNeededEmc(), yield);
        long received = original.call(machine, credit.net(), action);
        intake.commit(credit);
        thermal.auram$condenserThermals().burned(gross);
        return received;
    }
}
