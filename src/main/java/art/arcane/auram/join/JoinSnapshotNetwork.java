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

import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;

public final class JoinSnapshotNetwork {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "join_snapshot");
    private static final String PROTOCOL = "1";
    private static final AttributeKey<SharedJoinSnapshot.ServerSnapshot> OFFERED = AttributeKey.valueOf("auram.join.offered");
    private static final AttributeKey<Match> ACCEPTED = AttributeKey.valueOf("auram.join.accepted");
    private static final AttributeKey<SharedJoinSnapshot.ClientSnapshot> SNAPSHOT = AttributeKey.valueOf("auram.join.snapshot");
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
                .encoder((message, buffer) -> buffer.writeBytes(message.sections))
                .decoder(buffer -> new Offer(readBytes(buffer, SharedJoinSnapshot.SECTIONS * SharedJoinSnapshot.DIGEST_SIZE)))
                .loginIndex(Offer::getAsInt, Offer::setIndex)
                .consumerNetworkThread((message, context) -> {
                    context.get().enqueueWork(() -> acceptOffer(message, context.get()));
                    context.get().setPacketHandled(true);
                })
                .add();
        CHANNEL.messageBuilder(Answer.class, 1, NetworkDirection.LOGIN_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeByteArray(message.matches))
                .decoder(buffer -> new Answer(buffer.readByteArray(SharedJoinSnapshot.MATCH_BYTES)))
                .loginIndex(Answer::getAsInt, Answer::setIndex)
                .consumerNetworkThread(HandshakeHandler.indexFirst((handler, message, context) -> {
                    var channel = context.get().getNetworkManager().channel();
                    var offered = channel.attr(OFFERED).getAndSet(null);
                    if (offered != null) {
                        channel.attr(ACCEPTED).set(new Match(offered, BitSet.valueOf(message.matches)));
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
    }

    public static NetworkRegistry.LoginPayload offer(Connection connection) {
        if (connection.isMemoryConnection() || !CHANNEL.isRemotePresent(connection)) return null;
        var data = JoinSnapshots.server(ServerLifecycleHooks.getCurrentServer());
        if (data == null) return null;
        var buffer = new FriendlyByteBuf(Unpooled.buffer(SharedJoinSnapshot.SECTIONS * SharedJoinSnapshot.DIGEST_SIZE + 1));
        CHANNEL.encodeMessage(new Offer(data.sections()), buffer);
        connection.channel().attr(OFFERED).set(data);
        return new NetworkRegistry.LoginPayload(buffer, ID, "Auram join snapshot");
    }

    private static void acceptOffer(Offer message, NetworkEvent.Context context) {
        Connection connection = context.getNetworkManager();
        var snapshot = JoinSnapshots.client();
        var matches = new BitSet(SharedJoinSnapshot.SECTIONS);
        if (snapshot != null) {
            var available = snapshot.available();
            for (int i = available.nextSetBit(0); i >= 0; i = available.nextSetBit(i + 1)) {
                int start = i * SharedJoinSnapshot.DIGEST_SIZE;
                int end = start + SharedJoinSnapshot.DIGEST_SIZE;
                if (Arrays.equals(message.sections, start, end, snapshot.sections(), start, end)) matches.set(i);
            }
        }
        JoinSnapshots.LOGGER.info("Auram join snapshot matched {} of {} sections", matches.cardinality(), SharedJoinSnapshot.SECTIONS);
        if (!matches.isEmpty()) connection.channel().attr(SNAPSHOT).set(snapshot);
        CHANNEL.reply(new Answer(matches.toByteArray()), context);
    }

    public static Packet<?> shrink(MinecraftServer server, Connection connection, Packet<?> packet) {
        if (!(packet instanceof ClientboundUpdateRecipesPacket) && !(packet instanceof ClientboundUpdateTagsPacket)) return packet;
        if (connection.isMemoryConnection()) return packet;
        var snapshot = JoinSnapshots.server(server);
        var match = connection.channel().attr(ACCEPTED).get();
        if (snapshot == null || match == null || match.snapshot() != snapshot || match.sections().isEmpty()) return packet;

        if (packet instanceof ClientboundUpdateRecipesPacket recipes) {
            if (recipes.getRecipes().size() > SharedJoinSnapshot.MAX_RECIPES) return packet;
            var partition = snapshot.recipes().partition(recipes.getRecipes(), match.sections());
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
        if (mask == 0) return packet;
        CHANNEL.sendTo(new TagLayout(mask), connection, NetworkDirection.PLAY_TO_CLIENT);
        JoinSnapshots.LOGGER.debug("Sending {} live tag registries out of {}", live.size(), tags.getTags().size());
        return new ClientboundUpdateTagsPacket(live);
    }

    public static List<Recipe<?>> restoreRecipes(Connection connection, List<Recipe<?>> live) {
        int[] layout = connection.channel().attr(RECIPES).getAndSet(null);
        if (layout == null) return live;
        var snapshot = requireSnapshot(connection);
        long start = System.nanoTime();
        var recipes = SharedRecipeSnapshot.Partition.restore(layout, snapshot.buckets(), live);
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
        JoinSnapshots.LOGGER.info("Auram join reused {} tag registries and received {} live tag registries",
                tags.size() - live.size(), live.size());
        return tags;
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
        final byte[] sections;

        Offer(byte[] sections) {
            this.sections = sections;
        }
    }

    private static final class Answer extends Indexed {
        final byte[] matches;

        Answer(byte[] matches) {
            this.matches = matches;
        }
    }

    private record Match(SharedJoinSnapshot.ServerSnapshot snapshot, BitSet sections) {}
    private record RecipeLayout(int[] entries) {}
    private record TagLayout(int mask) {}
}
