package art.arcane.auram.join;

import art.arcane.auram.Auram;
import com.mojang.logging.LogUtils;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.RegistryLayer;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

@Mod.EventBusSubscriber(modid = Auram.MODID)
public final class JoinSnapshots {
    static final Logger LOGGER = LogUtils.getLogger();
    static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableSnapshot");
    private static final String FILE_NAME = "auram-join-snapshot.v2.gz";
    private static volatile ServerData serverData;
    private static volatile SharedJoinSnapshot.ClientSnapshot clientSnapshot;

    private JoinSnapshots() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void started(ServerStartedEvent event) {
        prepare(event.getServer(), false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void reload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            if (ModList.get().isLoaded("ftbquests")) QuestDefinitionNetwork.invalidate();
            prepare(event.getPlayerList().getServer(), false);
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ServerData current = serverData;
        if (current != null && current.server() == event.getServer()) serverData = null;
    }

    static SharedJoinSnapshot.ServerSnapshot server(MinecraftServer server) {
        ServerData current = serverData;
        return current != null && current.server() == server ? current.snapshot() : null;
    }

    public static void loadClientSnapshot() {
        if (!ENABLED) return;
        JoinRecipeGeneration.bundled();
        Path file = FMLPaths.GAMEDIR.get().resolve("config").resolve("auram").resolve(FILE_NAME);
        if (!Files.isRegularFile(file)) return;
        try {
            long start = System.nanoTime();
            var snapshot = SharedJoinSnapshot.open(file);
            clientSnapshot = snapshot;
            LOGGER.info("Prepared Auram join snapshot {} ({} recipes) in {} ms",
                    SharedJoinSnapshot.display(snapshot.digest()), snapshot.recipeCount(), elapsedMs(start));
        } catch (IOException | RuntimeException e) {
            LOGGER.info("Auram join snapshot unavailable: {}", e.toString());
        }
    }

    public static Iterable<Recipe<?>> portableClientRecipes() {
        var snapshot = clientSnapshot;
        if (snapshot == null) return List.of();
        return () -> snapshot.buckets().stream().flatMap(Collection::stream).iterator();
    }

    public static Map<ResourceLocation, List<ResourceLocation>> portableTagMembers(ResourceKey<? extends Registry<?>> key) {
        var snapshot = clientSnapshot;
        int index = SharedJoinSnapshot.STATIC_TAG_REGISTRIES.indexOf(key);
        if (snapshot == null || index < 0 || !snapshot.available().get(SharedRecipeSnapshot.BUCKET_COUNT + index)) return Map.of();
        return snapshot.tags().get(index).members();
    }

    public static String portableClientDigest() {
        var snapshot = clientSnapshot;
        return snapshot == null ? "" : HexFormat.of().formatHex(snapshot.digest());
    }

    static SharedJoinSnapshot.ClientSnapshot client() {
        return clientSnapshot;
    }

    static SharedJoinSnapshot.ServerSnapshot offer(MinecraftServer server, boolean memory) {
        var snapshot = server(server);
        if (snapshot != null && snapshot.local() != null && !memory) {
            // A world opened to LAN needs a content-addressed wire export.
            prepare(server, true);
            snapshot = server(server);
        }
        return snapshot;
    }

    private static void prepare(MinecraftServer server, boolean network) {
        String export = System.getProperty("auram.join.exportSnapshot");
        if (!ENABLED) return;
        serverData = null;
        try {
            long start = System.nanoTime();
            var tags = TagNetworkSerialization.serializeTagsToNetwork(server.registries());
            var recipes = server.getRecipeManager().getRecipes();
            var registries = server.registries().getLayer(RegistryLayer.STATIC);
            var snapshot = !network && !server.isDedicatedServer() && export == null
                    ? SharedJoinSnapshot.local(recipes, registries, tags)
                    : SharedJoinSnapshot.capture(recipes, registries, tags);
            serverData = new ServerData(server, snapshot);
            LOGGER.info("Auram server join snapshot {} ({} recipes, {} tag registries, {} bytes) in {} ms",
                    SharedJoinSnapshot.display(snapshot.digest()), snapshot.recipes().indices().size(),
                    SharedJoinSnapshot.STATIC_TAG_REGISTRIES.size(), snapshot.data() == null ? 0 : snapshot.data().length, elapsedMs(start));
            if (export != null) write(Path.of(export).toAbsolutePath(), snapshot.data());
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not prepare or export the Auram join snapshot", e);
        }
    }

    private static void write(Path path, byte[] data) throws IOException {
        Files.createDirectories(path.getParent());
        Path partial = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
        try {
            try (var output = new GZIPOutputStream(Files.newOutputStream(partial))) {
                output.write(data);
            }
            Files.move(partial, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            LOGGER.info("Exported Auram join snapshot to {}", path);
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    private static long elapsedMs(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    private record ServerData(MinecraftServer server, SharedJoinSnapshot.ServerSnapshot snapshot) {}
}
