package art.arcane.auram.compat;

import art.arcane.auram.Auram;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.resource.PathPackResources;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ExtraAlchemyBookAssets extends PathPackResources {
    private static final String NAMESPACE = "extraalchemy";
    private static final String BOOK = "patchouli_books/alchemist_guide";

    private ExtraAlchemyBookAssets(String name, Path root) {
        super(name, true, root);
    }

    @SubscribeEvent
    public static void register(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.CLIENT_RESOURCES) return;
        var mod = ModList.get().getModFileById(NAMESPACE);
        if (mod == null) return;
        Path root = mod.getFile().getSecureJar().getRootPath();
        if (!Files.isDirectory(root.resolve("data").resolve(NAMESPACE).resolve(BOOK))) return;
        event.addRepositorySource(packs -> {
            var name = Component.literal("Extra Alchemy legacy book");
            var info = new Pack.Info(name, SharedConstants.getCurrentVersion().getPackVersion(PackType.CLIENT_RESOURCES),
                    FeatureFlagSet.of());
            packs.accept(Pack.create("auram_extra_alchemy_book", name, true, id -> new ExtraAlchemyBookAssets(id, root),
                    info, PackType.CLIENT_RESOURCES, Pack.Position.BOTTOM, true, PackSource.BUILT_IN));
        });
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == PackType.CLIENT_RESOURCES ? Set.of(NAMESPACE) : Set.of();
    }

    @Override
    public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        if (type != PackType.CLIENT_RESOURCES || !id.getNamespace().equals(NAMESPACE) || !id.getPath().startsWith(BOOK + "/")
                || id.getPath().equals(BOOK + "/book.json")) return null;
        return super.getResource(PackType.SERVER_DATA, id);
    }

    @Override
    public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != PackType.CLIENT_RESOURCES || !NAMESPACE.equals(namespace)) return;
        String subtree;
        if (path.equals(BOOK) || path.startsWith(BOOK + "/")) {
            subtree = path;
        } else if (path.isEmpty() || BOOK.startsWith(path + "/")) {
            subtree = BOOK;
        } else {
            return;
        }
        super.listResources(PackType.SERVER_DATA, namespace, subtree,
                (id, supplier) -> { if (!id.getPath().equals(BOOK + "/book.json")) output.accept(id, supplier); });
    }
}
