package art.arcane.auram.join;

import io.netty.buffer.Unpooled;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import java.util.LinkedHashMap;
import java.util.TreeMap;
import java.util.Collections;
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
    private static final int VERSION = 3;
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
                int legacyEnd = buffer.writerIndex();
                var generation = JoinRecipeGeneration.capture(recipes);
                buffer.writeByteArray(generation.bytes);
                // Static Forge registries beyond the five legacy sections. World-defined
                // registries stay in the original tag packet.
                var extraTags = new TreeMap<ResourceLocation, byte[]>();
                staticRegistries.registries().forEach(entry -> {
                    var key = entry.key();
                    var payload = tags.get(key);
                    if (!STATIC_TAG_REGISTRIES.contains(key) && payload != null && !payload.isEmpty()) {
                        extraTags.put(key.location(), PortableTags.write(entry.value(), payload));
                    }
                });
                buffer.writeVarInt(extraTags.size());
                extraTags.forEach((name, section) -> {
                    buffer.writeResourceLocation(name);
                    buffer.writeByteArray(section);
                });
                if (buffer.writerIndex() > MAX_BYTES && legacyEnd <= MAX_BYTES) {
                    buffer.writerIndex(legacyEnd);
                    buffer.setByte(Integer.BYTES, 2);
                    extraTags.clear();
                }
                byte[] data = bytes(buffer);
                if (data.length > MAX_BYTES || recipeSnapshot.indices().size() > MAX_RECIPES) {
                    throw new IllegalArgumentException("Join snapshot exceeds the format limit");
                }
                return new ServerSnapshot(digest(data), bytes(sections), data, recipeSnapshot, Map.copyOf(tags), generation, List.copyOf(extraTags.keySet()), null);
            } finally {
                sections.release();
            }
        } finally {
            buffer.release();
        }
    }

    static ServerSnapshot local(Collection<Recipe<?>> recipes, RegistryAccess registries,
                                Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> tags) {
        var serverRecipes = SharedRecipeSnapshot.capture(recipes);
        var buckets = new ArrayList<List<Recipe<?>>>(SharedRecipeSnapshot.BUCKET_COUNT);
        for (var bucket : serverRecipes.buckets()) buckets.add(bucket.stream().map(SharedRecipeSnapshot::copy).toList());
        var generation = JoinRecipeGeneration.capture(recipes);
        var baseTags = new ArrayList<PortableTags>();
        for (var key : STATIC_TAG_REGISTRIES) baseTags.add(PortableTags.capture(registries.registryOrThrow(key), tags.get(key)));
        var extraTags = new TreeMap<ResourceLocation, PortableTags>();
        registries.registries().forEach(entry -> {
            var payload = tags.get(entry.key());
            if (!STATIC_TAG_REGISTRIES.contains(entry.key()) && payload != null && !payload.isEmpty()) {
                extraTags.put(entry.key().location(), PortableTags.capture(entry.value(), payload));
            }
        });
        // The local channel carries this revision in process. No full packet export, parse,
        // registry holder or server-owned recipe is needed to attach the client generation.
        var token = java.util.UUID.randomUUID();
        byte[] revision = java.nio.ByteBuffer.allocate(DIGEST_SIZE)
                .putLong(token.getMostSignificantBits()).putLong(token.getLeastSignificantBits()).array();
        byte[] sections = new byte[SECTIONS * DIGEST_SIZE];
        var all = new BitSet(SECTIONS);
        all.set(0, SECTIONS);
        var client = new ClientSnapshot(revision, sections, all, List.copyOf(buckets), List.copyOf(baseTags),
                serverRecipes.indices().size(), generation, Collections.unmodifiableMap(extraTags));
        return new ServerSnapshot(revision, sections, null, serverRecipes, Map.copyOf(tags), generation,
                List.copyOf(extraTags.keySet()), client);
    }

    static ClientSnapshot open(Path path) throws IOException {
        try (var compressed = new GZIPInputStream(Files.newInputStream(path))) {
            byte[] data = compressed.readNBytes(MAX_BYTES + 1);
            return open(data);
        }
    }

    static ClientSnapshot open(byte[] data) throws IOException {
        if (data.length > MAX_BYTES) throw new IOException("Join snapshot exceeds the format limit");
        var buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        var sections = new FriendlyByteBuf(Unpooled.buffer(SECTIONS * DIGEST_SIZE));
        try {
            int magic = buffer.readInt();
            int version = buffer.readVarInt();
            if (magic != MAGIC || (version != 2 && version != VERSION)) {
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
            JoinRecipeGeneration generation = null;
            var extraTags = new LinkedHashMap<ResourceLocation, PortableTags>();
            if (version >= 3) {
                generation = JoinRecipeGeneration.read(buffer.readByteArray(MAX_BYTES));
                int count = buffer.readVarInt();
                if (count < 0 || count > 4096) throw new IOException("Invalid tag registry count");
                for (int i = 0; i < count; i++) {
                    var key = buffer.readResourceLocation();
                    if (extraTags.put(key, PortableTags.read(buffer.readByteArray(MAX_BYTES))) != null) {
                        throw new IOException("Duplicate tag registry " + key);
                    }
                }
            }
            if (buffer.isReadable()) throw new IOException("Invalid join snapshot contents");
            return new ClientSnapshot(digest(data), bytes(sections), available, List.copyOf(buckets), List.copyOf(tags), total,
                    generation, Collections.unmodifiableMap(extraTags));
        } finally {
            sections.release();
            buffer.release();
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

    static byte[] digest(byte[] data) {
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
                          Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> tags,
                          JoinRecipeGeneration generation, List<ResourceLocation> extraTags, ClientSnapshot local) {}

    record ClientSnapshot(byte[] digest, byte[] sections, BitSet available, List<List<Recipe<?>>> buckets,
                          List<PortableTags> tags, int recipeCount, JoinRecipeGeneration generation,
                          Map<ResourceLocation, PortableTags> extraTags, Map<ResourceLocation, Integer> recipeCodes) {
        ClientSnapshot(byte[] digest, byte[] sections, BitSet available, List<List<Recipe<?>>> buckets,
                       List<PortableTags> tags, int recipeCount, JoinRecipeGeneration generation, Map<ResourceLocation, PortableTags> extraTags) {
            this(digest, sections, available, buckets, tags, recipeCount, generation, extraTags, index(buckets));
        }

        private static Map<ResourceLocation, Integer> index(List<List<Recipe<?>>> buckets) {
            var result = new java.util.HashMap<ResourceLocation, Integer>();
            for (int b = 0; b < buckets.size(); b++) {
                var rows = buckets.get(b);
                for (int i = 0; i < rows.size(); i++) result.put(rows.get(i).getId(), (i + 1) * SharedRecipeSnapshot.BUCKET_COUNT + b);
            }
            return Map.copyOf(result);
        }
    }
}
