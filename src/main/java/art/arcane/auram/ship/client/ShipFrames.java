package art.arcane.auram.ship.client;

import art.arcane.auram.ship.ShipFrame;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/** Moving grids in the client level, captured once per rendered frame. */
public final class ShipFrames {
    private static Boolean sable;
    private static List<ShipFrame> current = List.of();
    private static ClientLevel currentLevel;

    private ShipFrames() {}

    static List<ShipFrame> capture(ClientLevel level) {
        if (sable == null) sable = ModList.get().isLoaded("sable");
        if (!sable || level == null) {
            current = List.of();
        } else {
            List<ShipFrame> frames = new ArrayList<>();
            SableShips.collect(level, frames);
            current = frames;
        }
        currentLevel = level;
        return current;
    }

    /** Frames from the latest render frame. */
    public static List<ShipFrame> current(ClientLevel level) {
        return level == currentLevel ? current : List.of();
    }

    /** The frame whose block bounds contain this plot position. */
    public static ShipFrame containing(ClientLevel level, BlockPos plot) {
        for (ShipFrame frame : current(level)) {
            if (frame.contains(plot)) return frame;
        }
        return null;
    }
}
