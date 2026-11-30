package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class OriginNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Auram.MODID, "origins"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static Consumer<State> receiver;

    public enum Action { BEGIN, CANCEL, CONFIRM }
    public enum Status { READY, HOLDING, PREPARING, TRY_AGAIN }

    private record Choose(Action action, ResourceLocation id) {}
    public record Card(ResourceLocation id, String nameKey, ResourceLocation icon, int color) {}
    public record State(ResourceLocation selected, List<Card> choices, Status status) {}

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
                    if (player != null) OriginStart.choose(player, message.action(), message.id());
                }).add();
        CHANNEL.messageBuilder(State.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeBoolean(message.selected() != null);
                    if (message.selected() != null) out.writeResourceLocation(message.selected());
                    out.writeVarInt(message.choices().size());
                    for (Card card : message.choices()) {
                        out.writeResourceLocation(card.id());
                        out.writeUtf(card.nameKey());
                        out.writeResourceLocation(card.icon());
                        out.writeInt(card.color());
                    }
                    out.writeEnum(message.status());
                })
                .decoder(in -> {
                    ResourceLocation selected = in.readBoolean() ? in.readResourceLocation() : null;
                    int size = in.readVarInt();
                    if (size < 0 || size > 512) throw new IllegalArgumentException("Invalid number of origin options");
                    List<Card> options = new ArrayList<>(size);
                    for (int i = 0; i < size; i++) {
                        options.add(new Card(in.readResourceLocation(), in.readUtf(), in.readResourceLocation(), in.readInt()));
                    }
                    return new State(selected, List.copyOf(options), in.readEnum(Status.class));
                })
                .consumerMainThread((message, context) -> {
                    if (receiver != null) receiver.accept(message);
                }).add();
    }

    public static void setReceiver(Consumer<State> handler) {
        receiver = handler;
    }

    public static boolean choose(Connection connection, Action action, ResourceLocation id) {
        if (!available(connection)) return false;
        CHANNEL.sendToServer(new Choose(action, id));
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
        boolean resetting = OriginReset.pending(player);
        var selected = OriginApi.currentOrigin(player).orElse(null);
        List<Card> choices = !resetting && selected == null && ZeroDimension.contains(player.level())
                ? OriginApi.definitions().stream().limit(512)
                    .map(origin -> new Card(origin.id(), origin.nameKey(), origin.icon(), origin.color())).toList()
                : List.of();
        CHANNEL.sendTo(new State(selected, choices, resetting ? Status.PREPARING : status),
                player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void applySelection(net.minecraft.world.entity.player.Player player, State state) {
        OriginApi.syncSelection(player, state.selected());
    }
}
