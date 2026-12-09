package art.arcane.auram.compat.projecte;

import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import moze_intel.projecte.gameObjs.blocks.Condenser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;

import java.math.BigInteger;

@WailaPlugin
public final class CondenserJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        if (ModList.get().isLoaded("projecte")) registerServer(registration);
    }

    private static void registerServer(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(HeatProvider.INSTANCE, CondenserBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (ModList.get().isLoaded("projecte")) registerTooltip(registration);
    }

    private static void registerTooltip(IWailaClientRegistration registration) {
        registration.registerBlockComponent(HeatProvider.INSTANCE, Condenser.class);
    }

    private enum HeatProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("auram", "condenser_heat");
        private static final String LABEL = "auram:condenser_heat";
        private static final String FILL = "auram:condenser_heat_fill";

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof ThermalCondenser condenser) {
                var thermals = condenser.auram$condenserThermals();
                data.putString(LABEL, thermals.heat().divide(BigInteger.valueOf(1_000)).toString());
                data.putFloat(FILL, thermals.warmth());
            }
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var data = accessor.getServerData();
            if (!data.contains(LABEL)) return;
            var helper = tooltip.getElementHelper();
            var label = Component.translatable("auram.jade.condenser_heat", data.getString(LABEL));
            tooltip.add(helper.progress(data.getFloat(FILL), label, helper.progressStyle().color(0xFF365AD0),
                    BoxStyle.DEFAULT, true));
        }
    }
}
