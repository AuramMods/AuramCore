package art.arcane.auram.join;

import art.arcane.auram.Auram;
import art.arcane.auram.client.jei.StaticCreativeCategories;
import art.arcane.auram.client.jei.JeiSearchCatalog;
import art.arcane.auram.client.jei.PreparedJeiPlugins;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class JoinSnapshotClientSetup {
    private JoinSnapshotClientSetup() {}

    @SubscribeEvent
    public static void reloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            StaticCreativeCategories.resourcesChanged();
            if (ModList.get().isLoaded("jei")) {
                JeiSearchCatalog.invalidate();
                PreparedJeiPlugins.invalidate();
            }
        });
    }

    @SubscribeEvent
    public static void loadingComplete(FMLLoadCompleteEvent event) {
        if (ModList.get().isLoaded("jei")) event.enqueueWork(PreparedJeiPlugins::prepare);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(JoinSnapshots::loadClientSnapshot);
        if (ModList.get().isLoaded("jei")) {
            MinecraftForge.EVENT_BUS.register(JeiSearchCatalog.class);
            MinecraftForge.EVENT_BUS.register(PreparedJeiPlugins.class);
        }
        if (ModList.get().isLoaded("ftbquests")) {
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent tick) -> {
                if (tick.phase == TickEvent.Phase.END) QuestDefinitionClient.prepareAtTitle();
            });
        }
    }
}
