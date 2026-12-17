package art.arcane.auram.compat.citadel;

import com.github.alexthe666.citadel.client.event.EventGetFluidRenderType;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.EventBus;
import net.minecraftforge.eventbus.ListenerList;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;

import java.util.function.Consumer;

/**
 * Citadel posts a new {@link EventGetFluidRenderType} on {@link MinecraftForge#EVENT_BUS} for every fluid layer
 * lookup. {@link FluidLayerEventSkip} makes that handler return first when {@link #unobserved()} is true.
 * <p>
 * The check reads the same baked listener array that {@code EventBus.post} reads for this event and bus, so it
 * includes listeners inherited from {@link Event} and listeners added or removed at any time. Only the list and
 * bus identity are cached, never the answer. If the bus is not Forge's own {@link EventBus} or its id can't be
 * found, every lookup takes Citadel's original path.
 */
public final class FluidLayerEvents {
    private static final Object LOCK = new Object();
    private static volatile ListenerList listeners;
    private static volatile boolean unavailable;
    private static int busId;

    private FluidLayerEvents() {}

    /** True only when posting the event on {@link MinecraftForge#EVENT_BUS} now would reach no listener. */
    public static boolean unobserved() {
        ListenerList list = listeners;
        if (list == null) {
            if (unavailable) return false;
            list = resolve();
            if (list == null) return false;
        }
        return list.getListeners(busId).length == 0;
    }

    private static ListenerList resolve() {
        synchronized (LOCK) {
            if (listeners != null) return listeners;
            if (unavailable) return null;
            try {
                int id = busId(MinecraftForge.EVENT_BUS);
                if (id < 0) {
                    LogUtils.getLogger().warn("Could not identify the Forge event bus; Citadel fluid layer events will always be posted");
                    unavailable = true;
                    return null;
                }
                // EventBus.post reads event.getListenerList(); every instance of this class returns the same list.
                ListenerList list = new EventGetFluidRenderType(null, null).getListenerList();
                busId = id;
                listeners = list;
                return list;
            } catch (RuntimeException | LinkageError e) {
                LogUtils.getLogger().warn("Could not read Citadel fluid layer listeners; those events will always be posted", e);
                unavailable = true;
                return null;
            }
        }
    }

    /**
     * Finds the id {@code bus} registers listeners under by adding a listener for {@link Probe} and seeing which
     * per-bus array changed. Returns -1 unless exactly one did, or if {@code bus} is not Forge's {@link EventBus}.
     */
    static int busId(IEventBus bus) {
        if (bus.getClass() != EventBus.class) return -1;
        ListenerList probes = new Probe().getListenerList();
        int[] before = lengths(probes);
        Consumer<Probe> marker = probe -> {};
        bus.addListener(EventPriority.NORMAL, false, Probe.class, marker);
        try {
            int[] after = lengths(probes);
            if (after.length != before.length) return -1;
            int found = -1;
            for (int id = 0; id < after.length; id++) {
                if (after[id] == before[id]) continue;
                if (found >= 0) return -1;
                found = id;
            }
            return found;
        } finally {
            bus.unregister(marker);
        }
    }

    private static int[] lengths(ListenerList list) {
        int count = 0;
        while (true) {
            try {
                list.getListeners(count);
                count++;
            } catch (ArrayIndexOutOfBoundsException end) {
                break;
            }
        }
        int[] lengths = new int[count];
        for (int id = 0; id < count; id++) lengths[id] = list.getListeners(id).length;
        return lengths;
    }

    /** Only ever has the short-lived marker listener from {@link #busId}. */
    public static final class Probe extends Event {
        public Probe() {}
    }
}
