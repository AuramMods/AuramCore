package art.arcane.auram.client;

import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.FolderRepositorySource;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class BaseResourcePacksTest {
    private static final String METADATA = "{\"pack\":{\"pack_format\":15,\"description\":\"Test\"}}";
    private static final String ASSET = "assets/minecraft/test.txt";
    private static final ResourceLocation RESOURCE = ResourceLocation.withDefaultNamespace("test.txt");

    @Rule public final TemporaryFolder temporary = new TemporaryFolder();
    private Path game;
    private Path base;
    private Path config;

    @Before
    public void setup() throws IOException {
        SharedConstants.tryDetectVersion();
        game = temporary.getRoot().toPath();
        base = temporary.newFolder("oresourcepacks").toPath();
        config = base.resolve("packs.json");
    }

    @Test
    public void playerPackWinsWithoutPuttingBasePacksInTheRepository() throws IOException {
        folder(base.resolve("Textures"));
        zip("Os' Mix.zip");
        zip("disabled.zip");
        Files.writeString(config, """
                {"enabled":["Textures", "Os' Mix.zip"]}
                """);
        Path player = game.resolve("resourcepacks");
        folder(player.resolve("Textures"));
        var repository = new PackRepository(new FolderRepositorySource(player, PackType.CLIENT_RESOURCES, PackSource.DEFAULT));
        repository.reload();
        repository.setSelected(List.of("file/Textures"));
        try (var manager = load(repository.openAllSelected())) {
            assertEquals("file/Textures", manager.getResourceOrThrow(RESOURCE).sourcePackId());
            assertEquals(List.of("oresourcepacks/Textures", "oresourcepacks/Os' Mix.zip", "file/Textures"),
                    manager.listPacks().map(PackResources::packId).toList());
        }
        assertEquals(List.of("file/Textures"), List.copyOf(repository.getAvailableIds()));
        assertEquals(List.of("file/Textures"), List.copyOf(repository.getSelectedIds()));
    }

    @Test
    public void reloadReadsTheNewOrderAndSkipsBadEntries() throws IOException {
        folder(game.resolve("vanilla"));
        folder(base.resolve("folder"));
        zip("pack.zip");
        Files.writeString(base.resolve("broken.zip"), "not a zip");
        Files.writeString(config, """
                {"enabled":["folder", "missing.zip", "../vanilla", 42, "broken.zip", "pack.zip", "folder"]}
                """);
        List<PackResources> defaults = List.of(new PathPackResources("mod_resources", game, true),
                new PathPackResources("vanilla", game.resolve("vanilla"), true), new PathPackResources("fabric", game, true));
        try (var manager = load(defaults)) {
            assertEquals(List.of("mod_resources", "vanilla", "oresourcepacks/folder", "oresourcepacks/pack.zip", "fabric"),
                    manager.listPacks().map(PackResources::packId).toList());
            assertEquals("oresourcepacks/pack.zip", manager.getResourceOrThrow(RESOURCE).sourcePackId());
        }
        Files.writeString(config, """
                {"enabled":["pack.zip", "folder"]}
                """);
        try (var manager = load(defaults)) {
            assertEquals("oresourcepacks/folder", manager.getResourceOrThrow(RESOURCE).sourcePackId());
        }
    }

    @Test
    public void absentOrMalformedConfigLeavesNormalLoadingAlone() throws IOException {
        List<PackResources> selected = List.of();
        assertSame(selected, BaseResourcePacks.insert(game, selected));
        Files.writeString(config, "{broken");
        assertSame(selected, BaseResourcePacks.insert(game, selected));
    }

    private MultiPackResourceManager load(List<PackResources> selected) {
        return new MultiPackResourceManager(PackType.CLIENT_RESOURCES, BaseResourcePacks.insert(game, selected));
    }

    private void folder(Path path) throws IOException {
        Files.createDirectories(path.resolve(ASSET).getParent());
        Files.writeString(path.resolve("pack.mcmeta"), METADATA);
        Files.writeString(path.resolve(ASSET), "folder");
    }

    private void zip(String name) throws IOException {
        try (var output = new ZipOutputStream(Files.newOutputStream(base.resolve(name)))) {
            output.putNextEntry(new ZipEntry("pack.mcmeta"));
            output.write(METADATA.getBytes(StandardCharsets.UTF_8));
            output.putNextEntry(new ZipEntry(ASSET));
            output.write(name.getBytes(StandardCharsets.UTF_8));
        }
    }
}
