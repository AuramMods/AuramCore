package art.arcane.auram.join;

import art.arcane.auram.Auram;
import dev.ftb.mods.ftbquests.quest.ServerQuestFile;
import io.netty.buffer.Unpooled;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.HandshakeHandler;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.IntSupplier;

public final class QuestDefinitionNetwork {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "quest_definitions");
    private static final String PROTOCOL = "1";
    private static final int DIGEST_BYTES = 32;
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder.named(ID)
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(QuestDefinitionNetwork::accepts)
            .serverAcceptedVersions(QuestDefinitionNetwork::accepts)
            .simpleChannel();
    private static final AttributeKey<byte[]> OFFERED = AttributeKey.valueOf("auram.quest.offered");
    private static final AttributeKey<byte[]> AGREED = AttributeKey.valueOf("auram.quest.agreed");

    private QuestDefinitionNetwork() {}

    private static boolean accepts(String version) {
        return PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
                || NetworkRegistry.ACCEPTVANILLA.equals(version);
    }

    public static void register() {
        CHANNEL.messageBuilder(Offer.class, 0, NetworkDirection.LOGIN_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeBytes(message.digest))
                .decoder(buffer -> {
                    byte[] digest = new byte[DIGEST_BYTES];
                    buffer.readBytes(digest);
                    return new Offer(digest);
                })
                .loginIndex(Offer::getAsInt, Offer::setIndex)
                .consumerNetworkThread((message, supplier) -> {
                    var ctx = supplier.get();
                    ctx.enqueueWork(() -> CHANNEL.reply(new Answer(QuestDefinitionClient.reserve(
                            ctx.getNetworkManager(), message.digest)), ctx));
                    ctx.setPacketHandled(true);
                }).add();
        CHANNEL.messageBuilder(Answer.class, 1, NetworkDirection.LOGIN_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeBoolean(message.match))
                .decoder(buffer -> new Answer(buffer.readBoolean()))
                .loginIndex(Answer::getAsInt, Answer::setIndex)
                .consumerNetworkThread(HandshakeHandler.indexFirst((handler, message, supplier) -> {
                    var ctx = supplier.get();
                    var channel = ctx.getNetworkManager().channel();
                    byte[] digest = channel.attr(OFFERED).getAndSet(null);
                    if (message.match && digest != null) channel.attr(AGREED).set(digest);
                    ctx.setPacketHandled(true);
                })).add();
        CHANNEL.messageBuilder(Finish.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeBoolean(message.activate()))
                .decoder(buffer -> new Finish(buffer.readBoolean()))
                .consumerMainThread((message, supplier) -> QuestDefinitionClient.finish(
                        supplier.get().getNetworkManager(), message.activate())).add();
    }

    public static NetworkRegistry.LoginPayload offer(Connection connection) {
        if (!connection.isMemoryConnection() && !CHANNEL.isRemotePresent(connection)) return null;
        var file = ServerQuestFile.INSTANCE;
        if (file == null || !file.server.isSameThread()) return null;
        byte[] digest = ((QuestDefinitionWire.Revision) file).auram$definitionDigest();
        if (digest.length == 0) return null;
        var buffer = new FriendlyByteBuf(Unpooled.buffer(DIGEST_BYTES + 1));
        CHANNEL.encodeMessage(new Offer(digest), buffer);
        connection.channel().attr(OFFERED).set(digest);
        return new NetworkRegistry.LoginPayload(buffer, ID, "Auram quest definitions");
    }

    public static boolean activate(Connection connection, QuestDefinitionWire.Revision current) {
        byte[] agreed = connection.channel().attr(AGREED).getAndSet(null);
        if (agreed == null) return false;
        // markDirty, import, reload, or replacement of the whole file invalidates this offer.
        boolean activate = agreed == current.auram$definitionDigest();
        CHANNEL.sendTo(new Finish(activate), connection, NetworkDirection.PLAY_TO_CLIENT);
        return activate;
    }

    public static void invalidate() {
        if (ServerQuestFile.INSTANCE instanceof QuestDefinitionWire.Revision revision) revision.auram$invalidateDefinitions();
    }

    private abstract static class Indexed implements IntSupplier {
        private int index;
        @Override public int getAsInt() { return index; }
        void setIndex(int index) { this.index = index; }
    }

    private static final class Offer extends Indexed {
        final byte[] digest;
        Offer(byte[] digest) { this.digest = digest; }
    }

    private static final class Answer extends Indexed {
        final boolean match;
        Answer(boolean match) { this.match = match; }
    }

    private record Finish(boolean activate) {}
}
