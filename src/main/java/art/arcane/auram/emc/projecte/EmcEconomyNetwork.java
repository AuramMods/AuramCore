package art.arcane.auram.emc.projecte;

import art.arcane.auram.Auram;
import art.arcane.auram.emc.EmcEconomy;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.HashMap;
import java.util.Map;

/** Sends clients what ProjectE's own value sync does not carry: the precision scale and enchantment prices. */
public final class EmcEconomyNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(Auram.MODID, "emc_economy"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();

    public record Prices(long precision, Map<String, long[]> enchantments) {}

    private EmcEconomyNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Prices.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((prices, buffer) -> {
                    buffer.writeVarLong(prices.precision());
                    buffer.writeVarInt(prices.enchantments().size());
                    prices.enchantments().forEach((id, levels) -> {
                        buffer.writeUtf(id, 256);
                        buffer.writeVarInt(levels.length);
                        for (long l : levels) buffer.writeVarLong(l);
                    });
                })
                .decoder(buffer -> {
                    long precision = buffer.readVarLong();
                    int n = Math.min(buffer.readVarInt(), 4096);
                    Map<String, long[]> table = new HashMap<>();
                    for (int i = 0; i < n; i++) {
                        String id = buffer.readUtf(256);
                        int levels = Math.min(buffer.readVarInt(), 1024);
                        long[] v = new long[levels];
                        for (int l = 0; l < levels; l++) v[l] = buffer.readVarLong();
                        table.put(id, v);
                    }
                    return new Prices(precision, table);
                })
                .consumerMainThread((prices, context) -> {
                    EmcEconomy.setPrecision(prices.precision());
                    EmcEconomy.setEnchantmentTable(prices.enchantments());
                }).add();
    }

    private static Prices current() {
        return new Prices(EmcEconomy.precision(), EmcEconomy.enchantmentTable());
    }

    public static void send(ServerPlayer player) {
        if (player.connection == null) return;
        var connection = player.connection.connection;
        if (connection.isMemoryConnection()) return;
        if (CHANNEL.isRemotePresent(connection)) CHANNEL.sendTo(current(), connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static void broadcast() {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) send(player);
    }

    public static final class Listener {
        @SubscribeEvent
        public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            if (event.getEntity() instanceof ServerPlayer player) send(player);
        }
    }
}
