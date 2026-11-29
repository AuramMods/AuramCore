package art.arcane.auram.compat.thaumcraft;

import com.leclowndu93150.thaumaturge.registry.TTAttachments;
import com.leclowndu93150.thaumaturge.state.AttachmentData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

public final class ThaumcraftFlux {
    // Thaumaturge 1.1.17's AuraTickHandler uses these capacity multipliers to trigger rifts.
    private static final float[] LUNAR_CAPACITY = {1.15f, 1.05f, 1f, 0.95f, 0.85f, 0.95f, 1f, 1.05f};
    private static final float RIFT_THRESHOLD = 0.75f;

    private ThaumcraftFlux() {}

    public static float capture(ServerLevel level, LevelChunk chunk) {
        var aura = AttachmentData.getExistingDataOrNull(chunk, TTAttachments.AURA);
        if (aura == null || !aura.isInitialized()) return Float.NaN;
        float threshold = aura.getBase() * LUNAR_CAPACITY[level.getMoonPhase()] * RIFT_THRESHOLD;
        return threshold > 0f ? Math.max(0f, Math.min(1f, aura.getFlux() / (2f * threshold))) : 0f;
    }
}
