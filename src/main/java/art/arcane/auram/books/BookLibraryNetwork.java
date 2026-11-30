package art.arcane.auram.books;

import art.arcane.auram.Auram;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class BookLibraryNetwork {
    private static final String VERSION = "1";
    private static final int READ_TIMEOUT = 60;
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(ResourceLocation.fromNamespaceAndPath(Auram.MODID, "book_library"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();

    private static Consumer<Preview> previewReceiver;
    private static Consumer<Opened> openReceiver;
    private static Consumer<Held> heldReceiver;

    private BookLibraryNetwork() {}

    private record ListRequest() {}
    private record Open(long token, String key) {}
    private record Reading(long token, boolean active) {}
    public record Preview(String key, ItemStack stack) {}
    public record Opened(long token, ItemStack stack) {}
    public record Held(UUID reader, ItemStack stack) {}

    public static void register() {
        CHANNEL.messageBuilder(ListRequest.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {}).decoder(in -> new ListRequest())
                .consumerMainThread((message, ctx) -> list(ctx.get().getSender())).add();
        CHANNEL.messageBuilder(Preview.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeUtf(message.key(), 64);
                    writeStack(out, message.stack());
                })
                .decoder(in -> new Preview(in.readUtf(64), readStack(in)))
                .consumerMainThread((message, ctx) -> accept(previewReceiver, message)).add();
        CHANNEL.messageBuilder(Open.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    out.writeUtf(message.key(), 64);
                })
                .decoder(in -> new Open(in.readLong(), in.readUtf(64)))
                .consumerMainThread((message, ctx) -> open(ctx.get().getSender(), message)).add();
        CHANNEL.messageBuilder(Opened.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    writeStack(out, message.stack());
                })
                .decoder(in -> new Opened(in.readLong(), readStack(in)))
                .consumerMainThread((message, ctx) -> accept(openReceiver, message)).add();
        CHANNEL.messageBuilder(Reading.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    out.writeBoolean(message.active());
                })
                .decoder(in -> new Reading(in.readLong(), in.readBoolean()))
                .consumerMainThread((message, ctx) -> reading(ctx.get().getSender(), message)).add();
        CHANNEL.messageBuilder(Held.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeUUID(message.reader());
                    out.writeItem(message.stack());
                })
                .decoder(in -> new Held(in.readUUID(), in.readItem()))
                .consumerMainThread((message, ctx) -> accept(heldReceiver, message)).add();

        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(BookLibraryNetwork::tick);
        bus.addListener(BookLibraryNetwork::pickup);
        bus.addListener(BookLibraryNetwork::craft);
        bus.addListener(BookLibraryNetwork::login);
        bus.addListener(BookLibraryNetwork::logout);
        bus.addListener(BookLibraryNetwork::dimension);
        bus.addListener(BookLibraryNetwork::death);
        bus.addListener(BookLibraryNetwork::tracking);
    }

    public static void setReceivers(Consumer<Preview> previews, Consumer<Opened> open, Consumer<Held> held) {
        previewReceiver = previews;
        openReceiver = open;
        heldReceiver = held;
    }

    private static <T> void accept(Consumer<T> receiver, T message) {
        if (receiver != null) receiver.accept(message);
    }

    public static boolean available(Connection connection) {
        return connection.isMemoryConnection() || CHANNEL.isRemotePresent(connection);
    }

    public static void requestList() {
        CHANNEL.sendToServer(new ListRequest());
    }

    public static void requestOpen(long token, String key) {
        CHANNEL.sendToServer(new Open(token, key));
    }

    public static void reading(long token, boolean active) {
        CHANNEL.sendToServer(new Reading(token, active));
    }

    private static void writeStack(FriendlyByteBuf out, ItemStack stack) {
        out.writeNbt(stack.isEmpty() ? null : stack.save(new CompoundTag()));
    }

    private static ItemStack readStack(FriendlyByteBuf in) {
        var tag = in.readNbt();
        return tag == null ? ItemStack.EMPTY : ItemStack.of(tag);
    }

    private static void list(ServerPlayer player) {
        if (player == null || player instanceof FakePlayer) return;
        var session = session(player);
        if (session.subscribed) return;
        session.subscribed = true;
        var library = BookLibrary.get(player);
        library.refresh(player);
        sync(player, session, library);
    }

    private static void sync(ServerPlayer player, Session session, BookLibrary library) {
        int revision = library.revision(player);
        if (session.revision == revision) return;
        session.revision = revision;
        var previews = library.previews(player);
        for (String key : session.previews.keySet()) {
            if (!previews.containsKey(key)) send(player, new Preview(key, ItemStack.EMPTY));
        }
        previews.forEach((key, stack) -> {
            var previous = session.previews.get(key);
            if (previous == null || !ItemStack.matches(stack, previous)) send(player, new Preview(key, stack));
        });
        session.previews = previews;
    }

    private static void open(ServerPlayer player, Open request) {
        if (player == null || player instanceof FakePlayer) return;
        var session = session(player);
        long now = System.nanoTime();
        if (now - session.lastOpenNanos < 125_000_000L) {
            send(player, new Opened(request.token(), ItemStack.EMPTY));
            return;
        }
        session.lastOpenNanos = now;
        stopReading(player, session);
        ItemStack stack = BookLibrary.get(player).read(player, request.key());
        if (stack.isEmpty() || !player.isAlive() || player.isSpectator() || player.isUsingItem()
                || player.getCooldowns().isOnCooldown(stack.getItem())
                || !stack.isItemEnabled(player.level().enabledFeatures())) {
            send(player, new Opened(request.token(), ItemStack.EMPTY));
            return;
        }

        player.resetLastActionTime();
        if (stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK)) {
            if (stack.is(Items.WRITTEN_BOOK)) {
                WrittenBookItem.resolveBookComponents(stack, player.createCommandSourceStack(), player);
            }
            accept(player, session, request.token(), stack);
            return;
        }

        BookHand.with(player, stack.copy(), hand -> {
            if (ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND) != null) {
                send(player, new Opened(request.token(), ItemStack.EMPTY));
                return null;
            }
            // The acknowledgement must precede any opening packet sent by a native guide.
            accept(player, session, request.token(), stack);
            if (BookNetwork.useNative(player, hand).getResult() != InteractionResult.FAIL) {
                CarriedGuideOpened.post(player, stack);
            } else {
                stopReading(player, session);
                send(player, new Opened(request.token(), ItemStack.EMPTY));
            }
            return null;
        });
    }

    private static void accept(ServerPlayer player, Session session, long token, ItemStack book) {
        session.token = token;
        // Render the guide's item model without publishing title, contents or mod-specific NBT.
        session.display = new ItemStack(book.getItem());
        session.readUntil = player.server.getTickCount() + READ_TIMEOUT;
        send(player, new Opened(token, book));
    }

    private static void reading(ServerPlayer player, Reading request) {
        if (player == null) return;
        var session = SESSIONS.get(player);
        if (session == null || session.token != request.token() || session.display.isEmpty()) return;
        if (!request.active() || !player.isAlive() || player.isSpectator()) {
            stopReading(player, session);
            return;
        }
        session.readUntil = player.server.getTickCount() + READ_TIMEOUT;
        if (!session.reading) {
            session.reading = true;
            broadcast(player, session.display);
        }
    }

    private static void stopReading(ServerPlayer player, Session session) {
        if (session == null) return;
        if (session.reading) broadcast(player, ItemStack.EMPTY);
        session.reading = false;
        session.display = ItemStack.EMPTY;
    }

    private static void broadcast(ServerPlayer player, ItemStack stack) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> player), new Held(player.getUUID(), stack));
    }

    private static void tracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer observer && event.getTarget() instanceof ServerPlayer reader) {
            var session = SESSIONS.get(reader);
            if (session != null && session.reading && available(observer.connection.connection)) {
                send(observer, new Held(reader.getUUID(), session.display));
            }
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player instanceof FakePlayer || player.hasDisconnected()) return;
        var session = SESSIONS.get(player);
        if (session != null && !session.display.isEmpty()
                && (player.server.getTickCount() >= session.readUntil || !player.isAlive() || player.isSpectator())) {
            stopReading(player, session);
        }
        if (player.tickCount % 20 == 0) {
            var library = BookLibrary.get(player);
            library.refresh(player);
            if (session != null && session.subscribed) sync(player, session, library);
        }
    }

    public static void reset(ServerPlayer player) {
        var library = BookLibrary.get(player);
        library.reset(player);
        var session = SESSIONS.get(player);
        stopReading(player, session);
        if (session != null && session.subscribed) sync(player, session, library);
    }

    public static void grantJournalGuides(ServerPlayer player, Set<ResourceLocation> skills) {
        var library = BookLibrary.get(player);
        library.grantGuides(player, skills);
        var session = SESSIONS.get(player);
        if (session != null && session.subscribed) sync(player, session, library);
    }

    public static void captureInventoryBook(Player holder, ItemStack stack) {
        if (holder instanceof ServerPlayer player && !(player instanceof FakePlayer)
                && player.server.isSameThread() && CarriedBooks.canCapture(stack)) {
            BookLibrary.get(player).capture(player, stack);
        }
    }

    private static void pickup(PlayerEvent.ItemPickupEvent event) {
        captureInventoryBook(event.getEntity(), event.getStack());
    }

    private static void craft(PlayerEvent.ItemCraftedEvent event) {
        captureInventoryBook(event.getEntity(), event.getCrafting());
    }

    private static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) BookLibrary.get(player).refresh(player);
    }

    private static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stopReading(player, SESSIONS.remove(player));
    }

    private static void death(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stopReading(player, SESSIONS.get(player));
    }

    private static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) stopReading(player, SESSIONS.get(player));
    }

    private static Session session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player, ignored -> new Session());
    }

    private static void send(ServerPlayer player, Object message) {
        CHANNEL.sendTo(message, player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    private static final class Session {
        private int revision = -1;
        private long lastOpenNanos = System.nanoTime() - 125_000_000L;
        private boolean subscribed;
        private Map<String, ItemStack> previews = Map.of();
        private long token;
        private int readUntil;
        private boolean reading;
        private ItemStack display = ItemStack.EMPTY;
    }
}
