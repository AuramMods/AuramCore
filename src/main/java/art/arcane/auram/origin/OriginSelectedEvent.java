package art.arcane.auram.origin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;

public final class OriginSelectedEvent extends PlayerEvent {
    private final OriginDefinition origin;

    public OriginSelectedEvent(ServerPlayer player, OriginDefinition origin) {
        super(player);
        this.origin = origin;
    }

    public OriginDefinition origin() {
        return origin;
    }

    public ServerPlayer player() {
        return (ServerPlayer) getEntity();
    }
}
