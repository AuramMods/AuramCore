package art.arcane.auram.compat.thaumcraft;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntConsumer;

public final class ThaumicSight {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath("auram", "thaumic_sight"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final Map<ServerPlayer, Integer> SENT = new WeakHashMap<>();
    private static IntConsumer receive = rank -> {};

    private ThaumicSight() {}

    static void register() {
        CHANNEL.messageBuilder(Sight.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                // The original boolean occupies one byte. Older clients still read either unlocked rank as true.
                .encoder((sight, buf) -> buf.writeByte(sight.rank()))
                .decoder(buf -> new Sight(buf.readUnsignedByte()))
                .consumerMainThread((sight, context) -> receive.accept(sight.rank()))
                .add();
    }

    public static void setReceiver(IntConsumer receiver) {
        receive = receiver;
    }

    static void sync(ServerPlayer player) {
        var connection = player.connection.connection;
        if (!connection.isMemoryConnection() && !CHANNEL.isRemotePresent(connection)) return;
        int rank = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.SENSE);
        if (!Integer.valueOf(rank).equals(SENT.put(player, rank))) {
            CHANNEL.sendTo(new Sight(rank), connection, NetworkDirection.PLAY_TO_CLIENT);
        }
    }

    private record Sight(int rank) {}
}
