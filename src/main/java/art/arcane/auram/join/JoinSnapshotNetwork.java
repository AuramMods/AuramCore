package art.arcane.auram.join;

import art.arcane.auram.Auram;
import io.netty.buffer.Unpooled;
import io.netty.util.AttributeKey;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateTagsPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntSupplier;

public final class JoinSnapshotNetwork {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "join_snapshot");
    private static final String PROTOCOL = "1";
    private static final AttributeKey<SharedJoinSnapshot.ServerSnapshot> OFFERED = AttributeKey.valueOf("auram.join.offered");
    private static final AttributeKey<Match> ACCEPTED = AttributeKey.valueOf("auram.join.accepted");
    private static final AttributeKey<SharedJoinSnapshot.ClientSnapshot> SNAPSHOT = AttributeKey.valueOf("auram.join.snapshot");
    private static final AttributeKey<JoinRecipeGeneration> GENERATION = AttributeKey.valueOf("auram.join.generation");
    private static final AttributeKey<ExtraTagLayout> EXTRA_TAGS = AttributeKey.valueOf("auram.join.extendedTags");
    private static final AttributeKey<int[]> RECIPES = AttributeKey.valueOf("auram.join.recipes");
    private static final AttributeKey<Integer> TAGS = AttributeKey.valueOf("auram.join.tags");
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder.named(ID)
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(JoinSnapshotNetwork::acceptsVersion)
            .serverAcceptedVersions(JoinSnapshotNetwork::acceptsVersion)
            .simpleChannel();

    private JoinSnapshotNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Offer.class, 0, NetworkDirection.LOGIN_TO_CLIENT)
                .encoder((message, buffer) -> {
                    // Protocol 1 clients read only the existing fixed-size prefix.
                    buffer.writeBytes(message.sections);
                    if (message.digest != null) {
                        buffer.writeBytes(message.digest);
                        buffer.writeBytes(message.bundled);
                    }
                })
                .decoder(buffer -> {
                    var sections = readBytes(buffer, SharedJoinSnapshot.SECTIONS * SharedJoinSnapshot.DIGEST_SIZE);
                    return buffer.isReadable() ? new Offer(sections, readBytes(buffer, 32), readBytes(buffer, 32))
                            : new Offer(sections, null, null);
                })
                .loginIndex(Offer::getAsInt, Offer::setIndex)
                .consumerNetworkThread((message, context) -> {
                    context.get().enqueueWork(() -> acceptOffer(message, context.get()));
                    context.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(Answer.class, 1, NetworkDirection.LOGIN_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeByteArray(message.matches);
                    if (message.mode != 0) {
                        buffer.writeByte(message.mode);
                        buffer.writeByteArray(message.unavailable.toByteArray());
                        buffer.writeByteArray(message.tagMatches.toByteArray());
                    }
                })
                .decoder(buffer -> {
                    var matches = buffer.readByteArray(SharedJoinSnapshot.MATCH_BYTES);
                    if (!buffer.isReadable()) return new Answer(matches, 0, new BitSet(), new BitSet());
                    int mode = buffer.readUnsignedByte();
                    if (mode != 1 && mode != 2) throw new IllegalArgumentException("Unknown recipe generation");
                    return new Answer(matches, mode, BitSet.valueOf(buffer.readByteArray((SharedJoinSnapshot.MAX_RECIPES + 7) / 8)),
                            BitSet.valueOf(buffer.readByteArray(512)));
                })
                .loginIndex(Answer::getAsInt, Answer::setIndex)
                .consumerNetworkThread(HandshakeHandler.indexFirst((handler, message, context) -> {
                    var channel = context.get().getNetworkManager().channel();
                    var offered = channel.attr(OFFERED).getAndSet(null);
                    if (offered != null) {
                        var generation = switch (message.mode) {
                            case 1 -> offered.generation();
                            case 2 -> JoinRecipeGeneration.bundled();
                            default -> null;
                        };
                        var sections = BitSet.valueOf(message.matches);
                        if (message.mode == 1 && message.matches.length == 0) sections.set(0, SharedJoinSnapshot.SECTIONS);
                        channel.attr(ACCEPTED).set(new Match(offered, sections, generation, message.unavailable,
                                message.mode == 1 ? message.tagMatches : new BitSet()));
                    }
                    context.get().setPacketHandled(true);
                })).add();
        CHANNEL.messageBuilder(RecipeLayout.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarIntArray(message.entries()))
                .decoder(buffer -> new RecipeLayout(buffer.readVarIntArray(SharedJoinSnapshot.MAX_RECIPES)))
                .consumerMainThread((message, context) -> context.get().getNetworkManager().channel().attr(RECIPES)
                        .set(message.entries())).add();
        CHANNEL.messageBuilder(TagLayout.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeVarInt(message.mask()))
                .decoder(buffer -> new TagLayout(buffer.readVarInt()))
                .consumerMainThread((message, context) -> context.get().getNetworkManager().channel().attr(TAGS)
                        .set(message.mask())).add();
        CHANNEL.messageBuilder(ExtraTagLayout.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, buf) -> {
                    buf.writeCollection(m.keys, FriendlyByteBuf::writeResourceLocation);
                    buf.writeCollection(m.order, FriendlyByteBuf::writeResourceLocation);
                })
                .decoder(buf -> new ExtraTagLayout(readKeys(buf), readKeys(buf)))
                .consumerMainThread((m, ctx) -> ctx.get().getNetworkManager().channel().attr(EXTRA_TAGS).set(m)).add();
    }

    public static NetworkRegistry.LoginPayload offer(Connection connection) {
        if (!connection.isMemoryConnection() && !CHANNEL.isRemotePresent(connection)) return null;
        var data = JoinSnapshots.offer(ServerLifecycleHooks.getCurrentServer(), connection.isMemoryConnection());
        if (data == null) return null;
        var buffer = new FriendlyByteBuf(Unpooled.buffer(SharedJoinSnapshot.SECTIONS * SharedJoinSnapshot.DIGEST_SIZE + 1));
        CHANNEL.encodeMessage(new Offer(data.sections(), data.digest(), JoinRecipeGeneration.bundled().digest), buffer);
        connection.channel().attr(OFFERED).set(data);
        return new NetworkRegistry.LoginPayload(buffer, ID, "Auram join snapshot");
    }

    private static void acceptOffer(Offer message, NetworkEvent.Context context) {
        Connection connection = context.getNetworkManager();
        var snapshot = JoinSnapshots.client();
        // LocalChannel bypasses the packet codecs. Only exchange a digest and read the
        // frozen export bytes; the server's live recipes and registry holders stay on its side.
        if (message.digest != null && connection.isMemoryConnection()
                && (snapshot == null || !Arrays.equals(snapshot.digest(), message.digest))) {
            var server = JoinSnapshots.server(ServerLifecycleHooks.getCurrentServer());
            if (server != null && Arrays.equals(server.digest(), message.digest)) {
                try {
                    snapshot = server.local() != null ? server.local() : SharedJoinSnapshot.open(server.data());
                } catch (IOException | RuntimeException ex) {
                    JoinSnapshots.LOGGER.warn("Could not prepare the integrated join generation", ex);
                }
            }
        }
        int mode = 0;
        JoinRecipeGeneration generation = null;
        var tagMatches = new BitSet();
        if (message.digest != null) {
            if (snapshot != null && snapshot.generation() != null && Arrays.equals(snapshot.digest(), message.digest)
                    && snapshot.available().cardinality() == SharedJoinSnapshot.SECTIONS) {
                mode = 1;
                generation = snapshot.generation();
                int index = 0;
                for (var entry : snapshot.extraTags().entrySet()) {
                    if (entry.getValue().isAvailable(ResourceKey.createRegistryKey(entry.getKey()))) tagMatches.set(index);
                    index++;
                }
            } else if (Arrays.equals(JoinRecipeGeneration.bundled().digest, message.bundled)) {
                mode = 2;
                generation = JoinRecipeGeneration.bundled();
            }
        }
        var matches = new BitSet(SharedJoinSnapshot.SECTIONS);
        if (mode != 1 && snapshot != null) {
            var available = snapshot.available();
            for (int i = available.nextSetBit(0); i >= 0; i = available.nextSetBit(i + 1)) {
                int start = i * SharedJoinSnapshot.DIGEST_SIZE;
                int end = start + SharedJoinSnapshot.DIGEST_SIZE;
                if (Arrays.equals(message.sections, start, end, snapshot.sections(), start, end)) matches.set(i);
            }
        }
        JoinSnapshots.LOGGER.info("Auram join snapshot matched {} of {} sections (generation mode {})",
                mode == 1 ? SharedJoinSnapshot.SECTIONS : matches.cardinality(), SharedJoinSnapshot.SECTIONS, mode);
        if (mode == 1 || !matches.isEmpty()) connection.channel().attr(SNAPSHOT).set(snapshot);
        if (generation != null) connection.channel().attr(GENERATION).set(generation);
        CHANNEL.reply(new Answer(matches.toByteArray(), mode, generation == null ? new BitSet() : generation.unavailable(), tagMatches), context);
    }

    public static Packet<?> shrink(MinecraftServer server, Connection connection, Packet<?> packet) {
        if (!(packet instanceof ClientboundUpdateRecipesPacket) && !(packet instanceof ClientboundUpdateTagsPacket)) return packet;
        var snapshot = JoinSnapshots.server(server);
        var match = connection.channel().attr(ACCEPTED).get();
        if (snapshot == null || match == null || match.snapshot() != snapshot || (match.sections().isEmpty() && match.generation() == null)) return packet;

        if (packet instanceof ClientboundUpdateRecipesPacket recipes) {
            if (recipes.getRecipes().size() > SharedJoinSnapshot.MAX_RECIPES) return packet;
            var partition = snapshot.recipes().partition(recipes.getRecipes(), match.sections(), match.generation(), match.unavailable());
            if (partition == null) return packet;
            CHANNEL.sendTo(new RecipeLayout(partition.layout()), connection, NetworkDirection.PLAY_TO_CLIENT);
            JoinSnapshots.LOGGER.debug("Sending {} live recipes out of {}", partition.live().size(), recipes.getRecipes().size());
            return new ClientboundUpdateRecipesPacket(partition.live());
        }

        var tags = (ClientboundUpdateTagsPacket) packet;
        int mask = 0;
        var live = new HashMap<>(tags.getTags());
        var keys = SharedJoinSnapshot.STATIC_TAG_REGISTRIES;
        for (int i = 0; i < keys.size(); i++) {
            if (!match.sections().get(SharedRecipeSnapshot.BUCKET_COUNT + i)) continue;
            var key = keys.get(i);
            var frozen = snapshot.tags().get(key);
            var current = live.get(key);
            if (frozen != null && current != null && PortableTags.wireMembers(frozen).equals(PortableTags.wireMembers(current))) {
                mask |= 1 << i;
                live.remove(key);
            }
        }
        var extra = new ArrayList<ResourceLocation>();
        for (int i = match.tagMatches.nextSetBit(0); i >= 0 && i < snapshot.extraTags().size(); i = match.tagMatches.nextSetBit(i + 1)) {
            var name = snapshot.extraTags().get(i);
            var key = ResourceKey.createRegistryKey(name);
            var frozen = snapshot.tags().get(key);
            var current = live.get(key);
            if (frozen != null && current != null && PortableTags.wireMembers(frozen).equals(PortableTags.wireMembers(current))) {
                live.remove(key);
                extra.add(name);
            }
        }
        if (mask == 0 && extra.isEmpty()) return packet;
        if (match.generation != null) {
            var order = tags.getTags().keySet().stream().map(ResourceKey::location).toList();
            CHANNEL.sendTo(new ExtraTagLayout(extra, order), connection, NetworkDirection.PLAY_TO_CLIENT);
        }
        CHANNEL.sendTo(new TagLayout(mask), connection, NetworkDirection.PLAY_TO_CLIENT);
        JoinSnapshots.LOGGER.debug("Sending {} live tag registries out of {}", live.size(), tags.getTags().size());
        return new ClientboundUpdateTagsPacket(live);
    }

    public static List<Recipe<?>> restoreRecipes(Connection connection, List<Recipe<?>> live) {
        int[] layout = connection.channel().attr(RECIPES).getAndSet(null);
        if (layout == null) return live;
        var snapshot = connection.channel().attr(SNAPSHOT).get();
        var generation = connection.channel().attr(GENERATION).get();
        long start = System.nanoTime();
        var recipes = SharedRecipeSnapshot.Partition.restore(layout, snapshot, live, generation);
        JoinSnapshots.LOGGER.info("Auram join reused {} recipes and received {} live recipes ({} ms to bind)",
                recipes.size() - live.size(), live.size(), (System.nanoTime() - start) / 1_000_000);
        return recipes;
    }

    public static Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> restoreTags(
            Connection connection, RegistryAccess registries,
            Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> live) {
        Integer mask = connection.channel().attr(TAGS).getAndSet(null);
        if (mask == null) return live;
        var snapshot = requireSnapshot(connection);
        var tags = new HashMap<>(live);
        var keys = SharedJoinSnapshot.STATIC_TAG_REGISTRIES;
        for (int i = 0; i < keys.size(); i++) {
            var key = keys.get(i);
            if ((mask & (1 << i)) != 0) {
                var payload = snapshot.tags().get(i).bind(registries.registryOrThrow(key));
                if (payload.isEmpty() || tags.putIfAbsent(key, payload) != null) {
                    throw new IllegalStateException("Invalid cached tag registry " + key.location());
                }
            }
        }
        var extra = connection.channel().attr(EXTRA_TAGS).getAndSet(null);
        if (extra != null) {
            for (var name : extra.keys) {
                var key = ResourceKey.createRegistryKey(name);
                var section = snapshot.extraTags().get(name);
                if (section == null || tags.putIfAbsent(key, section.bind(registries.registryOrThrow(key))) != null) {
                    throw new IllegalStateException("Invalid cached tag registry " + name);
                }
            }
        }
        JoinSnapshots.LOGGER.info("Auram join reused {} tag registries and received {} live tag registries",
                tags.size() - live.size(), live.size());
        if (extra == null) return tags;
        Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> ordered = new LinkedHashMap<>();
        for (var name : extra.order) {
            var key = ResourceKey.createRegistryKey(name);
            var payload = tags.get(key);
            if (payload == null || ordered.put(key, payload) != null) throw new IllegalStateException("Invalid tag order");
        }
        if (ordered.size() != tags.size()) throw new IllegalStateException("Incomplete tag order");
        return ordered;
    }

    private static List<ResourceLocation> readKeys(FriendlyByteBuf buf) {
        int n = buf.readVarInt();
        if (n < 0 || n > 4096) throw new IllegalArgumentException("Invalid tag layout size");
        var keys = new ArrayList<ResourceLocation>(n);
        for (int i = 0; i < n; i++) keys.add(buf.readResourceLocation());
        return List.copyOf(keys);
    }

    private static SharedJoinSnapshot.ClientSnapshot requireSnapshot(Connection connection) {
        var snapshot = connection.channel().attr(SNAPSHOT).get();
        if (snapshot == null) throw new IllegalStateException("The server sent join cache references without an agreed snapshot");
        return snapshot;
    }

    public static void finishJoin(Connection connection) {
        if (connection.channel().hasAttr(ACCEPTED)) connection.channel().attr(ACCEPTED).set(null);
    }

    private static boolean acceptsVersion(String version) {
        return PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
                || NetworkRegistry.ACCEPTVANILLA.equals(version);
    }

    private static byte[] readBytes(FriendlyByteBuf buffer, int length) {
        byte[] bytes = new byte[length];
        buffer.readBytes(bytes);
        return bytes;
    }

    private abstract static class Indexed implements IntSupplier {
        private int index;

        @Override public int getAsInt() { return index; }
        void setIndex(int index) { this.index = index; }
    }

    private static final class Offer extends Indexed {
        final byte[] sections, digest, bundled;

        Offer(byte[] sections, byte[] digest, byte[] bundled) {
            this.sections = sections;
            this.digest = digest;
            this.bundled = bundled;
        }
    }

    private static final class Answer extends Indexed {
        final byte[] matches;

        final int mode;
        final BitSet unavailable, tagMatches;

        Answer(byte[] matches, int mode, BitSet unavailable, BitSet tagMatches) {
            this.matches = matches;
            this.mode = mode;
            this.unavailable = unavailable;
            this.tagMatches = tagMatches;
        }
    }

    private record Match(SharedJoinSnapshot.ServerSnapshot snapshot, BitSet sections, JoinRecipeGeneration generation,
                         BitSet unavailable, BitSet tagMatches) {}
    private record ExtraTagLayout(List<ResourceLocation> keys, List<ResourceLocation> order) {}
    private record RecipeLayout(int[] entries) {}
    private record TagLayout(int mask) {}
}
