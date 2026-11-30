package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Consumer;

public final class OriginResetNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Auram.MODID, "origin_reset"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static Consumer<Prompt> receiver;

    public enum Action { BEGIN, RELEASE, CONFIRM, DECLINE }
    public enum Status { OFFER, HOLDING, CLOSED, FAILED, COMPLETED }

    private record Response(UUID token, Action action) {}
    public record Prompt(UUID token, Status status, String requester) {}

    private OriginResetNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Response.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((msg, buf) -> {
                    buf.writeUUID(msg.token());
                    buf.writeEnum(msg.action());
                })
                .decoder(buf -> new Response(buf.readUUID(), buf.readEnum(Action.class)))
                .consumerMainThread((msg, context) -> {
                    ServerPlayer sender = context.get().getSender();
                    if (sender != null) OriginReset.respond(sender, msg.token(), msg.action());
                }).add();
        CHANNEL.messageBuilder(Prompt.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((msg, buf) -> {
                    buf.writeUUID(msg.token());
                    buf.writeEnum(msg.status());
                    buf.writeUtf(msg.requester(), 256);
                })
                .decoder(buf -> new Prompt(buf.readUUID(), buf.readEnum(Status.class), buf.readUtf(256)))
                .consumerMainThread((msg, context) -> {
                    if (receiver != null) receiver.accept(msg);
                }).add();
    }

    public static void setReceiver(Consumer<Prompt> handler) {
        receiver = handler;
    }

    static boolean available(Connection connection) {
        return connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection);
    }

    static void send(ServerPlayer player, UUID token, Status status, String requester) {
        if (available(player.connection.connection)) {
            CHANNEL.sendTo(new Prompt(token, status, requester),
                    player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
        }
    }

    public static void respond(Connection connection, UUID token, Action action) {
        if (available(connection)) CHANNEL.sendToServer(new Response(token, action));
    }
}
