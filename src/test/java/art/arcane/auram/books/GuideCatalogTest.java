package art.arcane.auram.books;

import art.arcane.auram.Auram;
import art.arcane.auram.origin.GuidePolicy;
import com.google.gson.JsonParser;
import org.junit.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

public class GuideCatalogTest {
    @Test
    public void coreSuppliesEveryAuthoredGuideToInterface() throws Exception {
        GuidePolicy.install();
        try (var stream = Auram.class.getResourceAsStream("/auram/journal-guides.json")) {
            assertNotNull(stream);
            var entries = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
            var guides = JournalGuides.guides();
            assertFalse(guides.isEmpty());
            assertEquals(entries.size(), guides.size());
            assertEquals(guides.size(), guides.stream().map(JournalGuides.Guide::key).distinct().count());
            for (int index = 0; index < entries.size(); index++) {
                var entry = entries.get(index).getAsJsonObject();
                var guide = guides.get(index);
                assertEquals(entry.get("item").getAsString(), guide.item().toString());
                assertEquals(entry.get("skill").getAsString(), guide.skill().toString());
                assertEquals(Long.parseUnsignedLong(entry.get("chapter").getAsString(), 16), guide.chapter());
                assertSame(guide, JournalGuides.match(guide.item(), guide.tag()));
            }
        }
    }
}
