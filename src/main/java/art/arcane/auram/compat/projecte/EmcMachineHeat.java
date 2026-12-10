package art.arcane.auram.compat.projecte;

import art.arcane.auram.light.Light;
import art.arcane.auram.vapor.Vapor;
import moze_intel.projecte.gameObjs.block_entities.EmcBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.math.BigInteger;

public final class EmcMachineHeat {
    private static final ResourceLocation EMITTER = ResourceLocation.fromNamespaceAndPath("auram", "projecte_heat");
    private final EmcThermals thermals = new EmcThermals();
    private float lastVapor;
    private int lastLight;

    public EmcThermals thermals() {
        return thermals;
    }

    public void beginTick(EmcBlockEntity machine, long gameTime) {
        if (thermals.beginTick(gameTime)) machine.markDirty(false);
    }

    public void finishTick(EmcBlockEntity machine) {
        if (thermals.endTick()) machine.markDirty(false);
        updateEffects(machine);
    }

    public void updateEffects(EmcBlockEntity machine) {
        if (!(machine.getLevel() instanceof ServerLevel server)) return;
        var pos = machine.getBlockPos();
        float vapor = thermals.vaporRate();
        int light = thermals.lightLevel();
        if (vapor != lastVapor) {
            if (vapor == 0) Vapor.stopEmitter(server, EMITTER, pos.above());
            else Vapor.setEmitter(server, EMITTER, pos.above(), vapor);
            lastVapor = vapor;
        }
        if (light != lastLight) {
            if (light == 0) Light.stopEmitter(server, EMITTER, pos);
            else Light.setEmitter(server, EMITTER, pos, 0x2645BE, light / 15f);
            lastLight = light;
        }
    }

    public void remove(EmcBlockEntity machine) {
        if (machine.getLevel() instanceof ServerLevel server && server.getServer().isSameThread()) {
            if (lastVapor != 0) Vapor.stopEmitter(server, EMITTER, machine.getBlockPos().above());
            if (lastLight != 0) Light.stopEmitter(server, EMITTER, machine.getBlockPos());
        }
        lastVapor = 0;
        lastLight = 0;
    }

    public void load(CompoundTag data) {
        byte[] heat = data.getByteArray("HeatTwentieths");
        boolean legacy = heat.length == 0;
        BigInteger units;
        if (legacy) {
            byte[] whole = data.getByteArray("Heat");
            units = whole.length == 0 ? BigInteger.ZERO : new BigInteger(whole).multiply(BigInteger.valueOf(20));
        } else {
            units = new BigInteger(heat);
        }
        thermals.restore(units, data.getInt("Cooling"), legacy ? 0 : data.getInt("BurnProgress"),
                data.getBoolean("Overheated"));
    }

    public void save(CompoundTag data) {
        data.putByteArray("HeatTwentieths", thermals.heatUnits().toByteArray());
        data.putInt("Cooling", thermals.cooling());
        data.putInt("BurnProgress", thermals.burnProgress());
        data.putBoolean("Overheated", thermals.overheated());
    }
}
