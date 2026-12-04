package art.arcane.auram.storage;

import art.arcane.auram.AuramConfig;
import com.electronwill.nightconfig.core.CommentedConfig;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class RegionCompressionConfigTest {
    @Test
    public void removesOldOptOutWithoutChangingOtherServerSettings() {
        var oldConfig = CommentedConfig.inMemory();
        oldConfig.set("backgroundRegionCompression", false);
        var surfaceMap = oldConfig.createSubConfig();
        surfaceMap.set("enabled", false);
        oldConfig.set("surfaceMap", surfaceMap);

        AuramConfig.SERVER_SPEC.correct(oldConfig);

        assertFalse(oldConfig.contains("backgroundRegionCompression"));
        assertEquals(Boolean.FALSE, oldConfig.get("surfaceMap.enabled"));
    }
}
