package art.arcane.auram.client.particles;

import com.google.common.hash.Hashing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.logging.LogUtils;
import net.lopymine.itp.family.FamilyParticleData;
import net.lopymine.itp.family.cache.FamilyParticlesCacheManager;
import net.lopymine.itp.family.generation.batch.ItemRenderRequest;
import net.lopymine.itp.family.generation.batch.RenderedItemImages;
import net.lopymine.itp.utils.iac.RenderedFluidImage;
import net.lopymine.itp.utils.iac.RenderedItemImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public final class ParticleImageCache {
    private static final int BATCH = 16;
    private ParticleImageCache() {}

    public static RenderedItemImages render(List<ItemRenderRequest> requests, Operation<RenderedItemImages> render) {
        var level = Minecraft.getInstance().level;
        if (level == null || requests.isEmpty()) return render.call(requests);
        var images = new RenderedItemImages();
        var missing = new ArrayList<ItemRenderRequest>(BATCH);
        for (var request : requests) {
            if (Minecraft.getInstance().level != level) break;
            var pixels = read(file(request));
            if (pixels != null) {
                if (request.isFluid()) images.putFluid(request.item(), fluidImage(request, pixels));
                else images.putItem(request.item(), new RenderedItemImage(pixels));
            } else {
                missing.add(request);
                if (missing.size() == BATCH) {
                    renderMissing(missing, images, render);
                    missing.clear();
                }
            }
        }
        if (!missing.isEmpty() && Minecraft.getInstance().level == level) renderMissing(missing, images, render);
        return images;
    }

    private static void renderMissing(List<ItemRenderRequest> missing, RenderedItemImages images,
                                      Operation<RenderedItemImages> render) {
        var results = render.call(missing);
        for (var request : missing) {
            RenderedItemImage image;
            if (request.isFluid()) {
                var fluid = results.getFluid(request.item());
                if (fluid == null) continue;
                images.putFluid(request.item(), fluid);
                image = fluid;
            } else {
                image = results.get(request.item(), FamilyParticleData.TextureExtractMode.ITEM);
                if (image == null) continue;
                images.putItem(request.item(), image);
            }
            write(file(request), image.getColors());
        }
    }

    private static Path file(ItemRenderRequest request) {
        // Different display items (e.g. boats) can request the same bucket's fluid pixels.
        var id = request.isFluid() ? net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(request.bucket()) : request.itemId();
        String key = Hashing.sha256().hashString((request.isFluid() ? "fluid/" : "item/") + id, StandardCharsets.UTF_8).toString();
        // The mod's explicit cache invalidation also clears these intermediates.
        return FamilyParticlesCacheManager.FOLDER.resolve(".auram-images-v1").resolve(key.substring(0, 2)).resolve(key + ".gz");
    }

    private static RenderedFluidImage fluidImage(ItemRenderRequest request, ArrayList<RenderedItemImage.Pixel> pixels) {
        var state = request.bucket().getFluid().defaultFluidState();
        var extensions = IClientFluidTypeExtensions.of(state);
        return new RenderedFluidImage(pixels, new RenderedFluidImage.ColorGetter() {
            public int getFallback(BlockState block) { return extensions.getTintColor(); }
            public int getWorld(BlockState block, ClientLevel level, BlockPos pos) {
                return extensions.getTintColor(state, level, pos);
            }
        });
    }

    private static ArrayList<RenderedItemImage.Pixel> read(Path file) {
        try (var in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
            int textures = in.readInt();
            if (textures < 0) throw new IOException("Negative texture count");
            var names = new ArrayList<ResourceLocation>();
            names.add(null);
            for (int i = 0; i < textures; i++) names.add(new ResourceLocation(in.readUTF()));
            int count = in.readInt();
            if (count < 0) throw new IOException("Negative pixel count");
            var pixels = new ArrayList<RenderedItemImage.Pixel>(Math.min(count, 4096));
            for (int i = 0; i < count; i++) {
                int index = in.readInt();
                if (index < 0 || index >= names.size()) throw new IOException("Invalid texture index");
                pixels.add(new RenderedItemImage.Pixel(names.get(index), in.readInt(), in.readInt(), in.readInt()));
            }
            if (in.read() != -1) throw new IOException("Trailing pixels");
            return pixels;
        } catch (NoSuchFileException missing) {
            return null;
        } catch (IOException | net.minecraft.ResourceLocationException corrupt) {
            LogUtils.getLogger().warn("Rebuilding unreadable Item Particles image {}", file, corrupt);
            return null;
        }
    }

    private static void write(Path file, List<RenderedItemImage.Pixel> pixels) {
        try {
            Files.createDirectories(file.getParent());
            Path temp = Files.createTempFile(file.getParent(), ".item-", ".part");
            try {
                try (var out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(temp))))) {
                    var names = new LinkedHashMap<ResourceLocation, Integer>();
                    for (var pixel : pixels) {
                        if (pixel.texture() != null) names.computeIfAbsent(pixel.texture(), id -> names.size() + 1);
                    }
                    out.writeInt(names.size());
                    for (var texture : names.keySet()) out.writeUTF(texture.toString());
                    out.writeInt(pixels.size());
                    for (var pixel : pixels) {
                        out.writeInt(names.getOrDefault(pixel.texture(), 0));
                        out.writeInt(pixel.x());
                        out.writeInt(pixel.y());
                        out.writeInt(pixel.color());
                    }
                }
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not save Item Particles image {}", file, e);
        }
    }
}
