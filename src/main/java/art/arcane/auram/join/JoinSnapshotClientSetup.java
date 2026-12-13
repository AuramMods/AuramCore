package art.arcane.auram.join;

import art.arcane.auram.Auram;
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
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(JoinSnapshots::loadClientSnapshot);
        if (ModList.get().isLoaded("ftbquests")) {
            MinecraftForge.EVENT_BUS.addListener((TickEvent.ClientTickEvent tick) -> {
                if (tick.phase == TickEvent.Phase.END) QuestDefinitionClient.prepareAtTitle();
            });
        }
    }
}
