package art.arcane.auram.compat.thaumcraft;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class ThaumicSight {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath("auram", "thaumic_sight"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final Map<ServerPlayer, Boolean> SENT = new WeakHashMap<>();
    private static Consumer<Boolean> receive = enabled -> {};

    private ThaumicSight() {}

    static void register() {
        CHANNEL.messageBuilder(Sight.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((sight, buf) -> buf.writeBoolean(sight.enabled()))
                .decoder(buf -> new Sight(buf.readBoolean()))
                .consumerMainThread((sight, context) -> receive.accept(sight.enabled()))
                .add();
    }

    public static void setReceiver(Consumer<Boolean> receiver) {
        receive = receiver;
    }

    static void sync(ServerPlayer player) {
        var connection = player.connection.connection;
        if (!connection.isMemoryConnection() && !CHANNEL.isRemotePresent(connection)) return;
        boolean enabled = ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.SENSE) > 0;
        if (!Boolean.valueOf(enabled).equals(SENT.put(player, enabled))) {
            CHANNEL.sendTo(new Sight(enabled), connection, NetworkDirection.PLAY_TO_CLIENT);
        }
    }

    private record Sight(boolean enabled) {}
}
