package art.arcane.auram.mixin.projecte.condenser;

import art.arcane.auram.compat.projecte.CondenserIntake;
import art.arcane.auram.compat.projecte.CondenserThermals;
import art.arcane.auram.compat.projecte.ThermalCondenser;
import art.arcane.auram.light.Light;
import art.arcane.auram.vapor.Vapor;
import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import moze_intel.projecte.gameObjs.block_entities.EmcChestBlockEntity;
import moze_intel.projecte.gameObjs.registration.impl.BlockEntityTypeRegistryObject;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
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
    @Unique private static final ResourceLocation auram$emitter = ResourceLocation.fromNamespaceAndPath("auram", "condenser_heat");
    @Unique private static final String auram$tag = "auram:condenser";
    @Unique private final CondenserThermals auram$thermals = new CondenserThermals();
    @Unique private final CondenserIntake auram$intake = new CondenserIntake();
    @Unique private float auram$lastVapor;
    @Unique private int auram$lastLight;

    protected CondenserHeatMixin(BlockEntityTypeRegistryObject<? extends EmcChestBlockEntity> type,
                                 BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public CondenserThermals auram$condenserThermals() {
        return auram$thermals;
    }

    @Override
    public CondenserIntake auram$condenserIntake() {
        return auram$intake;
    }

    @Inject(method = "tickServer", at = @At("HEAD"), remap = false)
    private static void auram$dissipate(Level level, BlockPos pos, BlockState state,
                                       CondenserBlockEntity machine, CallbackInfo ci) {
        var self = (CondenserHeatMixin) (Object) machine;
        if (self.auram$thermals.beginTick()) machine.markDirty(false);
    }

    @Inject(method = "tickServer", at = @At("RETURN"), remap = false)
    private static void auram$finishTick(Level level, BlockPos pos, BlockState state,
                                        CondenserBlockEntity machine, CallbackInfo ci) {
        var self = (CondenserHeatMixin) (Object) machine;
        if (self.auram$thermals.endTick()) machine.markDirty(false);
        if (level instanceof ServerLevel server) self.auram$updateEffects(server, pos);
    }

    @Unique
    private void auram$updateEffects(ServerLevel level, BlockPos pos) {
        float vapor = auram$thermals.vaporRate();
        int light = auram$thermals.lightLevel();
        if (vapor != auram$lastVapor) {
            if (vapor == 0) Vapor.stopEmitter(level, auram$emitter, pos.above());
            else Vapor.setEmitter(level, auram$emitter, pos.above(), vapor);
            auram$lastVapor = vapor;
        }
        if (light != auram$lastLight) {
            if (light == 0) Light.stopEmitter(level, auram$emitter, pos);
            else Light.setEmitter(level, auram$emitter, pos, 0x2645BE, light / 15f);
            auram$lastLight = light;
        }
    }

    @Override
    public void setRemoved() {
        if (getLevel() instanceof ServerLevel server && server.getServer().isSameThread()) {
            if (auram$lastVapor != 0) Vapor.stopEmitter(server, auram$emitter, getBlockPos().above());
            if (auram$lastLight != 0) Light.stopEmitter(server, auram$emitter, getBlockPos());
        }
        auram$lastVapor = 0;
        auram$lastLight = 0;
        super.setRemoved();
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void auram$load(CompoundTag tag, CallbackInfo ci) {
        CompoundTag data = tag.getCompound(auram$tag);
        byte[] heat = data.getByteArray("Heat");
        auram$thermals.restore(heat.length > 0 ? new BigInteger(heat) : BigInteger.ZERO,
                data.getInt("Cooling"), data.getInt("BurnProgress"), data.getBoolean("Overheated"));
        byte[] carry = data.getByteArray("TaxCarry");
        auram$intake.restore(carry.length > 0 ? new BigDecimal(new BigInteger(carry), data.getInt("TaxScale")) : BigDecimal.ZERO);
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void auram$save(CompoundTag tag, CallbackInfo ci) {
        CompoundTag data = new CompoundTag();
        data.putByteArray("Heat", auram$thermals.heat().toByteArray());
        data.putInt("Cooling", auram$thermals.cooling());
        data.putInt("BurnProgress", auram$thermals.burnProgress());
        data.putBoolean("Overheated", auram$thermals.overheated());
        BigDecimal carry = auram$intake.carry();
        data.putByteArray("TaxCarry", carry.unscaledValue().toByteArray());
        data.putInt("TaxScale", carry.scale());
        tag.put(auram$tag, data);
    }
}
