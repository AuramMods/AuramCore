package art.arcane.auram;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class AtmosConfigTest {
    @Rule
    public final TemporaryFolder directory = new TemporaryFolder();

    @Test
    public void correctingTheSharedServerFilePreservesWeatherAndEconomySettings() throws Exception {
        var file = directory.getRoot().toPath().resolve("auram-server.toml");
        Files.writeString(file, """
                [weather]
                enabled = false
                radius = 41
                intervalMillis = 850
                chasePercent = 32
                [projecte]
                condenserMk1Yield = 0.72
                """);
        try (var config = CommentedFileConfig.builder(file).sync().build()) {
            config.load();
            AuramConfig.SERVER_SPEC.correct(config);
            config.save();
            config.load();
            assertFalse(config.get("weather.enabled"));
            assertEquals(41, config.getInt("weather.radius"));
            assertEquals(850, config.getInt("weather.intervalMillis"));
            assertEquals(32, config.getInt("weather.chasePercent"));
            assertEquals(0.72, config.<Double>get("projecte.condenserMk1Yield"), 0.0);
        }
    }
}
