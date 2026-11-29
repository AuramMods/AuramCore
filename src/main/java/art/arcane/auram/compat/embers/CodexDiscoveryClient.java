package art.arcane.auram.compat.embers;

import com.rekindled.embers.gui.GuiCodex;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

public final class CodexDiscoveryClient {
    private CodexDiscoveryClient() {}

    public static void install(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, CodexDiscoveryClient::onOpen);
    }

    private static void onOpen(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof GuiCodex) || event.getCurrentScreen() instanceof GuiCodex) return;
        var game = Minecraft.getInstance();
        var listener = game.getConnection();
        if (listener != null && game.player != null && EmbersProgress.carriesCodex(game.player)) {
            CodexDiscovery.send(listener.getConnection());
        }
    }
}
