package art.arcane.auram.vapor.client;

import art.arcane.auram.field.VoxelGrid.Position;
import art.arcane.auram.field.VoxelOccupancy;
import art.arcane.auram.field.VoxelOccupancy.SectionOccupancy;

import java.util.HashMap;
import java.util.Map;

import static art.arcane.auram.field.VoxelGrid.VAPOR;

/** Submit and take under the worker's input lock, then freeze the detached batch outside it. */
final class VaporTerrainUpdates {
    record Batch(Position origin, Map<Position, SectionOccupancy> edits) {
        VoxelOccupancy apply(Map<Position, SectionOccupancy> workerSections) {
            edits.forEach((key, value) -> {
                if (value == null) workerSections.remove(key);
                else workerSections.put(key, value);
            });
            return new VoxelOccupancy(origin, workerSections);
        }
    }

    private Position origin, takenOrigin, takenLow, takenHigh;
    private Map<Position, SectionOccupancy> pending = new HashMap<>();

    void submit(Position next, Map<Position, SectionOccupancy> edits) {
        origin = next;
        edits.forEach((key, value) -> {
            // Retain a tombstone only where the worker may already own a section.
            if (value == null && !inTakenWindow(key)) pending.remove(key);
            else pending.put(key, value);
        });
        edits.clear();
    }

    private boolean inTakenWindow(Position key) {
        return takenLow != null && key.x() >= takenLow.x() && key.x() <= takenHigh.x()
                && key.y() >= takenLow.y() && key.y() <= takenHigh.y()
                && key.z() >= takenLow.z() && key.z() <= takenHigh.z();
    }

    boolean ready() { return origin != null; }

    Batch take() {
        if (origin == null || origin.equals(takenOrigin) && pending.isEmpty()) return null;
        if (!origin.equals(takenOrigin)) {
            takenOrigin = origin;
            takenLow = origin.section();
            takenHigh = VAPOR.lastSection(origin);
        }
        Map<Position, SectionOccupancy> edits = Map.of();
        if (!pending.isEmpty()) {
            edits = pending;
            pending = new HashMap<>();
        }
        return new Batch(origin, edits);
    }
}
