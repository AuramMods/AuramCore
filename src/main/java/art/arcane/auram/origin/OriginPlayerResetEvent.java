package art.arcane.auram.origin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.Event;

/** Posted on the server thread in Zero. Integrations can erase external data for this player. */
public final class OriginPlayerResetEvent extends Event {
    private final ServerPlayer player;

    public OriginPlayerResetEvent(ServerPlayer player) {
        this.player = player;
    }

    public ServerPlayer player() {
        return player;
    }
}
