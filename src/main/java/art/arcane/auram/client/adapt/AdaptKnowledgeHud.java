package art.arcane.auram.client.adapt;

import art.arcane.adapt.client.AdaptClient;
import art.arcane.auram.Auram;
import art.arcane.auram.compat.adapt.AdaptKnowledgeNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Auram.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AdaptKnowledgeHud {
    private AdaptKnowledgeHud() {}

    public interface Receiver {
        void auram$receiveKnowledge(AdaptKnowledgeNetwork.Gain gain);
    }

    public interface Row {
        void auram$startKnowledgeRow(String skill, int level, double progress, long now);
        void auram$addKnowledge(long amount, long now);
        String auram$knowledgeLabel();
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("adapt")) {
            event.enqueueWork(() -> AdaptKnowledgeNetwork.setReceiver(AdaptKnowledgeHud::receive));
        }
    }

    private static void receive(AdaptKnowledgeNetwork.Gain gain) {
        var client = AdaptClient.instance();
        if (client != null) ((Receiver) (Object) client.hud().model()).auram$receiveKnowledge(gain);
    }
}
