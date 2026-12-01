package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import io.netty.util.AttributeKey;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

public final class OriginNetwork {
    private static final String VERSION = "3";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Auram.MODID, "origins"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final AttributeKey<State> CLIENT_STATE = AttributeKey.valueOf("auram:origin_state");
    private static final ResourceLocation STATE_REQUEST = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "origin_state");
    private static final ResourceLocation PLAY_STARTED = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "origin_play_started");
    private static final Card RANDOM_CARD = new Card(OriginApi.RANDOM, "gui.auram.origin.random",
            ResourceLocation.fromNamespaceAndPath("minecraft", "textures/item/ender_pearl.png"), 0x87cdc7);

    public enum Action { BEGIN, CANCEL, CONFIRM, REVEAL_SEEN }
    public enum Status { READY, HOLDING, PREPARING, TRY_AGAIN }

    private record Choose(Action action, ResourceLocation id) {}
    public record Card(ResourceLocation id, String nameKey, ResourceLocation icon, int color) {}
    public record State(ResourceLocation selected, List<Card> choices, Status status, Card revealed, int prepared, int total, boolean strictTools) {
        public State(ResourceLocation selected, List<Card> choices, Status status) {
            this(selected, choices, status, null);
        }

        public State(ResourceLocation selected, List<Card> choices, Status status, Card revealed) {
            this(selected, choices, status, revealed, 0, 0, false);
        }

        public boolean resetting() {
            // Reset snapshots hide all choices. Spawn preparation retains them.
            return status == Status.PREPARING && choices.isEmpty();
        }
    }

    private OriginNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Choose.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {
                    out.writeEnum(message.action());
                    out.writeResourceLocation(message.id());
                })
                .decoder(in -> new Choose(in.readEnum(Action.class), in.readResourceLocation()))
                .consumerMainThread((message, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player == null) return;
                    if (message.action() == Action.CANCEL && STATE_REQUEST.equals(message.id())) {
                        if (ZeroDimension.contains(player.level())) sync(player);
                    } else if (message.action() == Action.CANCEL && PLAY_STARTED.equals(message.id())) {
                        OriginSpawnProtection.startedPlaying(player);
                    } else {
                        OriginStart.choose(player, message.action(), message.id());
                    }
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeBoolean(message.selected() != null);
                    if (message.selected() != null) out.writeResourceLocation(message.selected());
                    out.writeVarInt(message.choices().size());
                    for (Card card : message.choices()) writeCard(out, card);
                    out.writeEnum(message.status());
                    out.writeVarInt(message.prepared());
                    out.writeVarInt(message.total());
                    out.writeBoolean(message.strictTools());
                    if (message.revealed() != null) writeCard(out, message.revealed());
                })
                .decoder(in -> {
                    ResourceLocation selected = in.readBoolean() ? in.readResourceLocation() : null;
                    int size = in.readVarInt();
                    if (size < 0 || size > 512) throw new IllegalArgumentException("Invalid number of origin options");
                    List<Card> options = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) options.add(readCard(in));
                    var status = in.readEnum(Status.class);
                    int prepared = in.readVarInt();
                    int total = in.readVarInt();
                    boolean strictTools = in.readBoolean();
                    return new State(selected, List.copyOf(options), status, in.isReadable() ? readCard(in) : null,
                            prepared, total, strictTools);
                })
                .consumerMainThread((message, context) -> context.get().getNetworkManager()
                        .channel().attr(CLIENT_STATE).set(message)).add();
    }

    private static void writeCard(FriendlyByteBuf out, Card card) {
        out.writeResourceLocation(card.id());
        out.writeUtf(card.nameKey());
        out.writeResourceLocation(card.icon());
        out.writeInt(card.color());
    }

    private static Card readCard(FriendlyByteBuf in) {
        return new Card(in.readResourceLocation(), in.readUtf(), in.readResourceLocation(), in.readInt());
    }

    public static State clientState(Connection connection) {
        return connection.channel().attr(CLIENT_STATE).get();
    }

    public static boolean aristocratToolHints() {
        var listener = net.minecraft.client.Minecraft.getInstance().getConnection();
        var state = listener == null ? null : clientState(listener.getConnection());
        return state != null && state.strictTools();
    }

    public static void requestState(Connection connection) {
        // An older server treats this as an ordinary cancellation for an unknown origin.
        choose(connection, Action.CANCEL, STATE_REQUEST);
    }

    public static boolean startedPlaying(Connection connection) {
        return choose(connection, Action.CANCEL, PLAY_STARTED);
    }

    public static void supplyLocalState(Connection connection, State expected, State state) {
        connection.channel().attr(CLIENT_STATE).compareAndSet(expected, state);
    }

    public static boolean choose(Connection connection, Action action, ResourceLocation id) {
        if (!available(connection)) return false;
        CHANNEL.sendTo(new Choose(action, id), connection, NetworkDirection.PLAY_TO_SERVER);
        return true;
    }

    static boolean available(Connection connection) {
        return connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection);
    }

    public static void sync(ServerPlayer player) {
        sync(player, OriginStart.status(player));
    }

    static void sync(ServerPlayer player, Status status) {
        if (!OriginStart.isLocalOwner(player) && !available(player.connection.connection)) return;
        CHANNEL.sendTo(snapshot(player, status), player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static State snapshot(ServerPlayer player) {
        return snapshot(player, OriginStart.status(player));
    }

    private static State snapshot(ServerPlayer player, Status status) {
        boolean resetting = OriginReset.pending(player);
        var selected = OriginApi.currentOrigin(player).orElse(null);
        if (resetting || selected != null || !ZeroDimension.contains(player.level())) {
            return new State(selected, List.of(), resetting ? Status.PREPARING : status, null, 0, 0,
                    !resetting && AristocratProgress.hybrid(player));
        }
        var preparation = OriginPreparation.current(player.server);
        if (preparation != null && preparation.running()) {
            return new State(null, List.of(), Status.READY, null, preparation.preparedCount(), preparation.total(), false);
        }
        var choices = new ArrayList<Card>();
        for (var origin : OriginStart.choices(player.server)) choices.add(card(origin));
        if (!choices.isEmpty()) choices.add(RANDOM_CARD);
        var revealed = OriginStart.revealedOrigin(player);
        return new State(null, List.copyOf(choices), status, revealed == null ? null : card(revealed));
    }

    private static Card card(OriginDefinition origin) {
        return new Card(origin.id(), origin.nameKey(), origin.icon(), origin.color());
    }

    public static void applySelection(net.minecraft.world.entity.player.Player player, State state) {
        OriginApi.syncSelection(player, state.selected());
    }
}
