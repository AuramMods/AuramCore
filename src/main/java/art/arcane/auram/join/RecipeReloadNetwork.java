package art.arcane.auram.join;

import art.arcane.auram.Auram;
import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class RecipeReloadNetwork {
    private static final String PROTOCOL = "1";
    private static final AttributeKey<Boolean> RELOADING = AttributeKey.valueOf("auram.join.reloading_recipes");
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(Auram.MODID, "recipe_reload"))
            .networkProtocolVersion(() -> PROTOCOL)
            .clientAcceptedVersions(RecipeReloadNetwork::acceptsVersion)
            .serverAcceptedVersions(RecipeReloadNetwork::acceptsVersion)
            .simpleChannel();

    private RecipeReloadNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Begin.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new Begin())
                .consumerMainThread((message, context) ->
                        context.get().getNetworkManager().channel().attr(RELOADING).set(true))
                .add();
    }

    public static void begin(Connection connection) {
        if (connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection)) {
            CHANNEL.sendTo(new Begin(), connection, NetworkDirection.PLAY_TO_CLIENT);
        }
    }

    public static boolean isReloading(Connection connection) {
        return connection.channel().hasAttr(RELOADING) && Boolean.TRUE.equals(connection.channel().attr(RELOADING).get());
    }

    public static void finish(Connection connection) {
        if (connection.channel().hasAttr(RELOADING)) connection.channel().attr(RELOADING).set(false);
    }

    private static boolean acceptsVersion(String version) {
        return PROTOCOL.equals(version) || NetworkRegistry.ABSENT.version().equals(version)
                || NetworkRegistry.ACCEPTVANILLA.equals(version);
    }

    private record Begin() {}
}
