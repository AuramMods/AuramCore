package art.arcane.auram.mixin.projecte.condenser;

import art.arcane.auram.compat.projecte.CondenserIntake;
import art.arcane.auram.compat.projecte.EmcMachineHeat;
import art.arcane.auram.compat.projecte.ThermalCondenser;
import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import moze_intel.projecte.gameObjs.block_entities.EmcChestBlockEntity;
import moze_intel.projecte.gameObjs.registration.impl.BlockEntityTypeRegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.math.BigDecimal;
import java.math.BigInteger;

@Mixin(CondenserBlockEntity.class)
abstract class CondenserHeatMixin extends EmcChestBlockEntity implements ThermalCondenser {
    @Unique private static final String auram$tag = "auram:condenser";
    @Unique private final EmcMachineHeat auram$heat = new EmcMachineHeat();
    @Unique private final CondenserIntake auram$intake = new CondenserIntake();

    protected CondenserHeatMixin(BlockEntityTypeRegistryObject<? extends EmcChestBlockEntity> type,
                                 BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public EmcMachineHeat auram$machineHeat() {
        return auram$heat;
    }

    @Override
    public CondenserIntake auram$condenserIntake() {
        return auram$intake;
    }

    @Inject(method = "tickServer", at = @At("HEAD"), remap = false)
    private static void auram$dissipate(Level level, BlockPos pos, BlockState state,
                                       CondenserBlockEntity machine, CallbackInfo ci) {
        var self = (CondenserHeatMixin) (Object) machine;
        self.auram$heat.beginTick(machine, level.getGameTime());
    }

    @Inject(method = "tickServer", at = @At("RETURN"), remap = false)
    private static void auram$finishTick(Level level, BlockPos pos, BlockState state,
                                        CondenserBlockEntity machine, CallbackInfo ci) {
        var self = (CondenserHeatMixin) (Object) machine;
        self.auram$heat.finishTick(machine);
    }

    @Override
    public void setRemoved() {
        auram$heat.remove(this);
        super.setRemoved();
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void auram$load(CompoundTag tag, CallbackInfo ci) {
        CompoundTag data = tag.getCompound(auram$tag);
        auram$heat.load(data);
        byte[] carry = data.getByteArray("TaxCarry");
        auram$intake.restore(carry.length > 0 ? new BigDecimal(new BigInteger(carry), data.getInt("TaxScale")) : BigDecimal.ZERO);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void auram$save(CompoundTag tag, CallbackInfo ci) {
        CompoundTag data = new CompoundTag();
        auram$heat.save(data);
        BigDecimal carry = auram$intake.carry();
        data.putByteArray("TaxCarry", carry.unscaledValue().toByteArray());
        data.putInt("TaxScale", carry.scale());
        tag.put(auram$tag, data);
    }
}
