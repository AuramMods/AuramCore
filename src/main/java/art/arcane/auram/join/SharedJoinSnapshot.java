package art.arcane.auram.join;

import io.netty.buffer.Unpooled;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.Recipe;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

final class SharedJoinSnapshot {
    private static final int VERSION = 2;
    static final int DIGEST_SIZE = 32;
    static final int MAX_BYTES = 48 * 1024 * 1024;
    static final int MAX_RECIPES = 150_000;
    private static final int MAGIC = 0x4155524A; // AURJ

    static final List<ResourceKey<? extends Registry<?>>> STATIC_TAG_REGISTRIES =
            List.of(Registries.BLOCK, Registries.ITEM, Registries.FLUID, Registries.ENTITY_TYPE, Registries.GAME_EVENT);
    static final int SECTIONS = SharedRecipeSnapshot.BUCKET_COUNT + STATIC_TAG_REGISTRIES.size();
    static final int MATCH_BYTES = (SECTIONS + Byte.SIZE - 1) / Byte.SIZE;

    private SharedJoinSnapshot() {}

    static ServerSnapshot capture(Collection<Recipe<?>> recipes, RegistryAccess staticRegistries,
                                  Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> tags) {
        SharedRecipeSnapshot.ServerRecipes recipeSnapshot = SharedRecipeSnapshot.capture(recipes);
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeInt(MAGIC);
            buffer.writeVarInt(VERSION);
            var sections = new FriendlyByteBuf(Unpooled.buffer(SECTIONS * DIGEST_SIZE));
            try {
                for (var bucket : recipeSnapshot.buckets()) {
                    writeSection(buffer, sections, SharedRecipeSnapshot.write(bucket));
                }
                for (var key : STATIC_TAG_REGISTRIES) {
                    writeSection(buffer, sections, PortableTags.write(staticRegistries.registryOrThrow(key), tags.get(key)));
                }
                byte[] data = bytes(buffer);
                if (data.length > MAX_BYTES || recipeSnapshot.indices().size() > MAX_RECIPES) {
                    throw new IllegalArgumentException("Join snapshot exceeds the format limit");
                }
                return new ServerSnapshot(digest(data), bytes(sections), data, recipeSnapshot, Map.copyOf(tags));
            } finally {
                sections.release();
            }
        } finally {
            buffer.release();
        }
    }

    static ClientSnapshot open(Path path) throws IOException {
        try (var compressed = new GZIPInputStream(Files.newInputStream(path))) {
            byte[] data = compressed.readNBytes(MAX_BYTES + 1);
            if (data.length > MAX_BYTES) throw new IOException("Join snapshot exceeds the format limit");
            var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
            var sections = new FriendlyByteBuf(Unpooled.buffer(SECTIONS * DIGEST_SIZE));
            try {
                if (buffer.readInt() != MAGIC || buffer.readVarInt() != VERSION) {
                    throw new IOException("Unrecognized join snapshot format");
                }
                var available = new BitSet(SECTIONS);
                var buckets = new ArrayList<List<Recipe<?>>>(SharedRecipeSnapshot.BUCKET_COUNT);
                int total = 0;
                for (int i = 0; i < SharedRecipeSnapshot.BUCKET_COUNT; i++) {
                    var bucket = SharedRecipeSnapshot.read(readSection(buffer, sections));
                    buckets.add(bucket == null ? List.of() : bucket);
                    if (bucket == null) continue;
                    available.set(i);
                    total += bucket.size();
                    if (total > MAX_RECIPES) throw new IOException("Join snapshot has too many recipes");
                }
                var tags = new ArrayList<PortableTags>();
                for (int i = 0; i < STATIC_TAG_REGISTRIES.size(); i++) {
                    PortableTags tagSection = PortableTags.read(readSection(buffer, sections));
                    tags.add(tagSection);
                    if (tagSection.isAvailable(STATIC_TAG_REGISTRIES.get(i))) {
                        available.set(SharedRecipeSnapshot.BUCKET_COUNT + i);
                    }
                }
                if (buffer.isReadable()) throw new IOException("Invalid join snapshot contents");
                return new ClientSnapshot(digest(data), bytes(sections), available, List.copyOf(buckets), List.copyOf(tags), total);
            } finally {
                sections.release();
                buffer.release();
            }
        }
    }

    private static void writeSection(FriendlyByteBuf buffer, FriendlyByteBuf digests, byte[] section) {
        buffer.writeByteArray(section);
        digests.writeBytes(digest(section));
    }

    private static byte[] readSection(FriendlyByteBuf buffer, FriendlyByteBuf digests) {
        byte[] section = buffer.readByteArray(MAX_BYTES);
        digests.writeBytes(digest(section));
        return section;
    }

    private static byte[] bytes(FriendlyByteBuf buffer) {
        byte[] bytes = new byte[buffer.readableBytes()];
        buffer.readBytes(bytes);
        return bytes;
    }

    private static byte[] digest(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    static String display(byte[] digest) {
        return HexFormat.of().formatHex(digest);
    }

    record ServerSnapshot(byte[] digest, byte[] sections, byte[] data,
                          SharedRecipeSnapshot.ServerRecipes recipes,
                          Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> tags) {}

    record ClientSnapshot(byte[] digest, byte[] sections, BitSet available, List<List<Recipe<?>>> buckets,
                          List<PortableTags> tags, int recipeCount) {}
}
