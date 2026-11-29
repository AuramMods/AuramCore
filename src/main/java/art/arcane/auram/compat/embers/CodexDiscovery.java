package art.arcane.auram.compat.embers;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CodexDiscovery {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath("auram", "embers_codex"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(CodexDiscovery::accepts)
            .serverAcceptedVersions(CodexDiscovery::accepts)
            .simpleChannel();

    private CodexDiscovery() {}

    private static boolean accepts(String remote) {
        return VERSION.equals(remote) || NetworkRegistry.ABSENT.equals(remote) || NetworkRegistry.ACCEPTVANILLA.equals(remote);
    }

    static void register() {
        CHANNEL.messageBuilder(Opened.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new Opened())
                .consumerMainThread((message, context) -> {
                    var player = context.get().getSender();
                    if (player != null) EmbersProgress.openedCodex(player);
                    context.get().setPacketHandled(true);
                })
                .add();
    }

    static void send(net.minecraft.network.Connection connection) {
        if (CHANNEL.isRemotePresent(connection)) CHANNEL.sendToServer(new Opened());
    }

    private record Opened() {}
}
