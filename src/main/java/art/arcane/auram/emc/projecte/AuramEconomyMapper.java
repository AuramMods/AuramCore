package art.arcane.auram.emc.projecte;

import art.arcane.auram.emc.EmcEconomy;
import art.arcane.auram.emc.core.EconomyRun;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.mojang.logging.LogUtils;
import moze_intel.projecte.api.mapper.EMCMapper;
import moze_intel.projecte.api.mapper.IEMCMapper;
import moze_intel.projecte.api.mapper.collector.IMappingCollector;
import moze_intel.projecte.api.nss.NSSItem;
import moze_intel.projecte.api.nss.NormalizedSimpleStack;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

/**
 * Hands ProjectE the computed economy as fixed values. With every other mapper disabled in the pack's
 * mapping.toml, ProjectE's own graph has no conversions and publishes exactly these values.
 */
@EMCMapper
public final class AuramEconomyMapper implements IEMCMapper<NormalizedSimpleStack, Long> {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public String getName() {
        return "AuramEconomyMapper";
    }

    @Override
    public String getDescription() {
        return "Auram's computed EMC economy: values from worldgen rarity, recipe inputs and processing energy. "
                + "Run with every other mapper disabled.";
    }

    @Override
    public void addMappings(IMappingCollector<NormalizedSimpleStack, Long> mapper, CommentedFileConfig config,
                            ReloadableServerResources serverResources, RegistryAccess registryAccess, ResourceManager resourceManager) {
        EconomyRun run;
        try {
            run = EmcEconomy.solve(serverResources.getRecipeManager(), registryAccess);
        } catch (Exception | LinkageError e) {
            LOGGER.error("Auram EMC economy failed to solve; ProjectE gets no values this reload", e);
            return;
        }
        int set = 0;
        for (var entry : run.values().entrySet()) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getKey().substring(2));
            if (id == null) continue;
            mapper.setValueBefore(NSSItem.createItem(id), entry.getValue());
            set++;
        }
        LOGGER.info("AuramEconomyMapper set {} values", set);
        EmcEconomyNetwork.broadcast();
    }
}
