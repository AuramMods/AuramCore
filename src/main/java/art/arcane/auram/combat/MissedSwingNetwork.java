package art.arcane.auram.combat;

import art.arcane.auram.Auram;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class MissedSwingNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Auram.MODID, "missed_swing"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();

    private enum Miss { MAIN_HAND }

    private MissedSwingNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Miss.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((miss, buffer) -> {})
                .decoder(buffer -> Miss.MAIN_HAND)
                .consumerMainThread((miss, context) -> {
                    ServerPlayer player = context.get().getSender();
                    if (player != null) {
                        player.resetLastActionTime();
                        // LivingEntity broadcasts the animation. ServerPlayer's one-argument
                        // overload also spends attack charge, even for an empty swing.
                        player.swing(InteractionHand.MAIN_HAND, false);
                    }
                }).add();
    }

    public static boolean available(Connection connection) {
        return connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection);
    }

    public static void send() {
        CHANNEL.sendToServer(Miss.MAIN_HAND);
    }
}
