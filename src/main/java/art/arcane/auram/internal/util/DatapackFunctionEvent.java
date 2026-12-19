package art.arcane.auram.internal.util;

import jdk.jfr.Category;
import jdk.jfr.Enabled;
import jdk.jfr.Event;
import jdk.jfr.EventType;
import jdk.jfr.Label;
import jdk.jfr.Name;
import jdk.jfr.StackTrace;

@Name(DatapackFunctionEvent.NAME)
@Label("Datapack function")
@Category({"Auram", "Server"})
@Enabled(false)
@StackTrace(false)
public final class DatapackFunctionEvent extends Event {
    public static final String NAME = "auram.DatapackFunction";
    private static final EventType TYPE = EventType.getEventType(DatapackFunctionEvent.class);

    @Label("Root function")
    public String function;

    @Label("Server tick")
    public int tick;

    @Label("Commands executed")
    public int commands;

    public static boolean recording() {
        return TYPE.isEnabled();
    }
}
