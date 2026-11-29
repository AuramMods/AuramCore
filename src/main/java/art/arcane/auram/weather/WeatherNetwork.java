package art.arcane.auram.weather;

import art.arcane.auram.Auram;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Consumer;

public final class WeatherNetwork {
    public static final ResourceKey<Level> ATUM =
            ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("atum", "atum"));
    public static final int TILE_SIZE = 16;
    public static final int TILE_CELLS = TILE_SIZE * TILE_SIZE;
    private static final String VERSION = "1";
    private static final ResourceLocation NAME = ResourceLocation.fromNamespaceAndPath(Auram.MODID, "weather");
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder.named(NAME)
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();

    public record Window(long id, int x, int z, int radius, int interval, ResourceKey<Level> dimension) {
        public boolean atum() { return dimension.equals(ATUM); }
        public boolean fluxOnly() { return !atum() && !dimension.equals(Level.OVERWORLD); }
    }
    public record Tile(long window, int x, int z, int[] cells, byte[] flux) {}
    private record ShaderOverride(boolean clear) {}

    private static volatile Consumer<Window> windowConsumer = window -> {};
    private static volatile Consumer<Tile> tileConsumer = tile -> {};
    private static volatile Consumer<Boolean> overrideConsumer = clear -> {};

    private WeatherNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(Window.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((window, buf) -> {
                    buf.writeLong(window.id);
                    buf.writeInt(window.x);
                    buf.writeInt(window.z);
                    buf.writeShort(window.radius);
                    buf.writeShort(window.interval);
                    if (window.atum() || window.fluxOnly()) buf.writeBoolean(window.atum());
                    // Keep the original Overworld and Atum prefixes readable by older clients.
                    if (window.fluxOnly()) buf.writeResourceLocation(window.dimension().location());
                })
                .decoder(buf -> {
                    long id = buf.readLong();
                    int x = buf.readInt();
                    int z = buf.readInt();
                    int radius = buf.readUnsignedShort();
                    int interval = buf.readUnsignedShort();
                    boolean atum = buf.isReadable() && buf.readBoolean();
                    var dimension = atum ? ATUM : buf.isReadable()
                            ? ResourceKey.create(Registries.DIMENSION, buf.readResourceLocation()) : Level.OVERWORLD;
                    return new Window(id, x, z, radius, interval, dimension);
                })
                .consumerMainThread((window, context) -> windowConsumer.accept(window))
                .add();
        CHANNEL.messageBuilder(Tile.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((tile, buf) -> {
                    buf.writeLong(tile.window);
                    buf.writeInt(tile.x);
                    buf.writeInt(tile.z);
                    for (int cell : tile.cells) {
                        buf.writeInt(cell);
                    }
                    // Weather-only peers can still consume the original prefix.
                    if (tile.flux != null) buf.writeBytes(tile.flux);
                })
                .decoder(buf -> {
                    long id = buf.readLong();
                    int x = buf.readInt();
                    int z = buf.readInt();
                    int[] cells = new int[TILE_CELLS];
                    for (int i = 0; i < cells.length; i++) {
                        cells[i] = buf.readInt();
                    }
                    byte[] flux = null;
                    if (buf.readableBytes() == TILE_CELLS) {
                        flux = new byte[TILE_CELLS];
                        buf.readBytes(flux);
                    }
                    return new Tile(id, x, z, cells, flux);
                })
                .consumerMainThread((tile, context) -> tileConsumer.accept(tile))
                .add();
        CHANNEL.messageBuilder(ShaderOverride.class, 2, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((override, buf) -> buf.writeBoolean(override.clear))
                .decoder(buf -> new ShaderOverride(buf.readBoolean()))
                .consumerMainThread((override, context) -> overrideConsumer.accept(override.clear))
                .add();
    }

    public static void receivers(Consumer<Window> windowReceiver, Consumer<Tile> tileReceiver,
                                 Consumer<Boolean> overrideReceiver) {
        windowConsumer = windowReceiver;
        tileConsumer = tileReceiver;
        overrideConsumer = overrideReceiver;
    }

    static boolean supported(ServerPlayer player) {
        var connection = player.connection.connection;
        var peer = NetworkHooks.getConnectionData(connection);
        return connection.isMemoryConnection() || (peer != null && VERSION.equals(peer.getChannels().get(NAME)));
    }

    static void send(ServerPlayer player, Object message) {
        CHANNEL.sendTo(message, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    static void override(ServerPlayer player, boolean clear) {
        send(player, new ShaderOverride(clear));
    }
}
