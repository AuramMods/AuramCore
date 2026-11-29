package art.arcane.auram.compat.arcane;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.valhelsia.valhelsia_core.api.common.counter.SerializableCounter;
import net.valhelsia.valhelsia_core.api.common.counter.capability.CounterCreator;
import net.valhelsia.valhelsia_core.api.common.counter.capability.CounterProvider;

public final class ArcaneFlightCounters {
    public static final ResourceLocation TIMER = ArcaneProgress.id("flight_timer");
    public static final String ORB_GRANTED_FLIGHT = "AuramArcaneGrantedFlight";
    private static final ResourceLocation PROVIDER = ResourceLocation.fromNamespaceAndPath("auram", "arcane_flight");

    private ArcaneFlightCounters() {}

    static void attach(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            event.addCapability(PROVIDER, new CounterProvider(CounterCreator.of(SerializableCounter::new, TIMER)));
        }
    }
}
