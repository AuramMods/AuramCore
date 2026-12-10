package art.arcane.auram.mixin.projecte.heat;

import art.arcane.auram.compat.projecte.EmcMachineHeat;
import art.arcane.auram.compat.projecte.EmcThermals;
import art.arcane.auram.compat.projecte.ThermalEmcMachine;
import art.arcane.auram.emc.EmcEconomy;
import art.arcane.auram.compat.projecte.StockCollectorTier;
import moze_intel.projecte.gameObjs.EnumCollectorTier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import moze_intel.projecte.api.capabilities.block_entity.IEmcStorage.EmcAction;
import moze_intel.projecte.gameObjs.block_entities.CapabilityEmcBlockEntity;
import moze_intel.projecte.gameObjs.block_entities.CollectorMK1BlockEntity;
import moze_intel.projecte.gameObjs.block_entities.RelayMK1BlockEntity;
import moze_intel.projecte.gameObjs.registration.impl.BlockEntityTypeRegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.math.BigInteger;

@Mixin(CollectorMK1BlockEntity.class)
abstract class CollectorHeatMixin extends CapabilityEmcBlockEntity implements ThermalEmcMachine {
    @Unique private static final String auram$tag = "auram:collector_heat";
    @Unique private final EmcMachineHeat auram$heat = new EmcMachineHeat();
    @Unique private double auram$bonusProgress;
    @Unique private EnumCollectorTier auram$tier;
    @Shadow @Final private long emcGen;

    protected CollectorHeatMixin(BlockEntityTypeRegistryObject<? extends CapabilityEmcBlockEntity> type,
                                 BlockPos pos, BlockState state, long capacity) {
        super(type, pos, state, capacity);
    }

    @Override
    public EmcMachineHeat auram$machineHeat() {
        return auram$heat;
    }

    @Inject(method = "tickServer", at = @At("HEAD"), remap = false)
    private static void auram$cool(Level level, BlockPos pos, BlockState state, CollectorMK1BlockEntity machine, CallbackInfo ci) {
        ((ThermalEmcMachine) machine).auram$machineHeat().beginTick(machine, level.getGameTime());
    }

    @Inject(method = "tickServer", at = @At("RETURN"), remap = false)
    private static void auram$finish(Level level, BlockPos pos, BlockState state, CollectorMK1BlockEntity machine, CallbackInfo ci) {
        ((ThermalEmcMachine) machine).auram$machineHeat().finishTick(machine);
    }

    @Inject(method = "<init>(Lmoze_intel/projecte/gameObjs/registration/impl/BlockEntityTypeRegistryObject;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lmoze_intel/projecte/gameObjs/EnumCollectorTier;)V",
            at = @At("TAIL"), remap = false)
    private void auram$rememberTier(BlockEntityTypeRegistryObject<?> type, BlockPos pos, BlockState state, EnumCollectorTier tier, CallbackInfo ci) {
        auram$tier = tier;
    }

    /**
     * Generation per tick becomes stock rate × v(diamond)/8192 × tier and global multipliers × heat rate. The
     * rounded emcGen ProjectE stored is divided back out, so rounding never changes the real output.
     */
    @ModifyConstant(method = "updateEmc", constant = @Constant(floatValue = 320f), remap = false)
    private float auram$scaleGeneration(float divisor) {
        double rate = EmcEconomy.collectorGlobal() * auram$heat.thermals().generationRate();
        if (auram$tier == null || emcGen <= 0) return (float) (divisor / rate);
        var stock = (StockCollectorTier) (Object) auram$tier;
        double exact = stock.auram$stockGen() * EmcEconomy.tie() * stock.auram$tierMultiplier();
        return (float) (divisor * emcGen / (exact * rate));
    }

    @WrapOperation(method = "updateEmc", remap = false, at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/gameObjs/block_entities/CollectorMK1BlockEntity;forceInsertEmc(JLmoze_intel/projecte/api/capabilities/block_entity/IEmcStorage$EmcAction;)J"))
    private long auram$heatFromGeneration(CollectorMK1BlockEntity machine, long amount, EmcAction action,
                                         Operation<Long> original) {
        if (auram$heat.thermals().overheated()) return 0;
        long generated = original.call(machine, amount, action);
        auram$heat.thermals().addEmc(BigInteger.valueOf(generated), EmcThermals.MK1_HEAT_PER_EMC);
        return generated;
    }

    @WrapWithCondition(method = "updateEmc", remap = false, at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/gameObjs/block_entities/CollectorMK1BlockEntity;sendRelayBonus()V"))
    private boolean auram$paceRelayBonus(CollectorMK1BlockEntity machine) {
        double rate = auram$heat.thermals().generationRate();
        if (rate == 0) {
            auram$bonusProgress = 0;
            return false;
        }
        auram$bonusProgress += EmcEconomy.collectorGlobal() * rate;
        machine.markDirty(false);
        if (auram$bonusProgress < 1) return false;
        auram$bonusProgress--;
        return true;
    }

    @WrapOperation(method = "sendRelayBonus", remap = false, at = @At(value = "INVOKE", target =
            "Lmoze_intel/projecte/gameObjs/block_entities/RelayMK1BlockEntity;addBonus()V"))
    private void auram$heatFromRelayBonus(RelayMK1BlockEntity relay, Operation<Void> original) {
        if (auram$heat.thermals().overheated()) return;
        long before = relay.getStoredEmc();
        original.call(relay);
        auram$heat.thermals().addEmc(BigInteger.valueOf(relay.getStoredEmc() - before), EmcThermals.MK1_HEAT_PER_EMC);
    }

    @Override
    public void setRemoved() {
        auram$heat.remove(this);
        super.setRemoved();
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void auram$read(CompoundTag tag, CallbackInfo ci) {
        var data = tag.getCompound(auram$tag);
        auram$heat.load(data);
        double progress = data.getDouble("RelayBonusProgress");
        auram$bonusProgress = progress >= 0 && progress < 1 ? progress : 0;
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void auram$write(CompoundTag tag, CallbackInfo ci) {
        var data = new CompoundTag();
        auram$heat.save(data);
        data.putDouble("RelayBonusProgress", auram$bonusProgress);
        tag.put(auram$tag, data);
    }
}
