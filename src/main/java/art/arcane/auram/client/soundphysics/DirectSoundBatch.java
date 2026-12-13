package art.arcane.auram.client.soundphysics;

import com.google.common.collect.ForwardingQueue;
import com.redsmods.sound_physics_perfected.storageclasses.RayHitData;
import com.redsmods.sound_physics_perfected.storageclasses.RaycastResult;
import com.redsmods.sound_physics_perfected.storageclasses.SoundData;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Travels with the original sound queue, so all worker chunks share only this batch's direct paths. */
public final class DirectSoundBatch extends ForwardingQueue<SoundData> {
    private final Queue<SoundData> sounds;
    private final ConcurrentHashMap<SoundData, List<RayHitData>> samples = new ConcurrentHashMap<>();
    private Output[] outputs;

    public DirectSoundBatch(Queue<SoundData> sounds) {
        this.sounds = sounds;
    }

    @Override protected Queue<SoundData> delegate() { return sounds; }

    public ConcurrentHashMap<SoundData, List<RayHitData>> samples() { return samples; }

    public void prepareOutputs(ConcurrentHashMap<SoundData, List<RayHitData>> destination) {
        outputs = new Output[samples.size()];
        int i = 0;
        for (var entry : samples.entrySet()) {
            // Green rays and ordinary red sounds create keys even when no direct hit qualifies.
            var hits = destination.computeIfAbsent(entry.getKey(), key -> new CopyOnWriteArrayList<>());
            outputs[i++] = new Output(hits, entry.getValue().toArray(RayHitData[]::new));
        }
        samples.clear();
    }

    public void addDirection(Vec3 initialDirection) {
        for (Output output : outputs) {
            for (RayHitData sample : output.samples) {
                var ray = new RaycastResult(sample.rayResult.totalDistance, initialDirection, sample.rayResult.hitEntity);
                output.hits.add(new RayHitData(ray, sample.direction, sample.weight, sample.muffleFac, sample.bounces));
            }
        }
    }

    private record Output(List<RayHitData> hits, RayHitData[] samples) {}
}
