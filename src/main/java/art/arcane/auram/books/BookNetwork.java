package art.arcane.auram.books;

import art.arcane.auram.Auram;
import art.arcane.auram.mixin.books.BookTextAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class BookNetwork {
    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(Auram.MODID, "carried_books"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .serverAcceptedVersions(NetworkRegistry.acceptMissingOr(VERSION))
            .simpleChannel();
    private static final Map<ServerGamePacketListenerImpl, EditSession> EDITING = new WeakHashMap<>();
    private static Consumer<Reply> receiver;

    private BookNetwork() {}

    private record Open(long token, CarriedBooks.Address address, String key) {}
    public record Reply(long token, boolean allowed, ItemStack signedBook) {}
    private record Edit(long token, ServerboundEditBookPacket packet) {}
    private record EditSession(long token, CarriedBooks.Owned book) {}

    public static void register() {
        CHANNEL.messageBuilder(Open.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    out.writeUtf(message.address().curiosSlot(), CarriedBooks.NAME_LIMIT);
                    out.writeVarInt(message.address().index());
                    out.writeUtf(message.address().member(), CarriedBooks.NAME_LIMIT);
                    out.writeUtf(message.key(), 64);
                })
                .decoder(in -> new Open(in.readLong(), new CarriedBooks.Address(
                        in.readUtf(CarriedBooks.NAME_LIMIT), in.readVarInt(), in.readUtf(CarriedBooks.NAME_LIMIT)),
                        in.readUtf(64)))
                .consumerMainThread((message, context) -> open(context.get().getSender(), message)).add();
        CHANNEL.messageBuilder(Reply.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    out.writeBoolean(message.allowed());
                    out.writeItem(message.signedBook());
                })
                .decoder(in -> new Reply(in.readLong(), in.readBoolean(), in.readItem()))
                .consumerMainThread((message, context) -> {
                    if (receiver != null) receiver.accept(message);
                }).add();
        CHANNEL.messageBuilder(Edit.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, out) -> {
                    out.writeLong(message.token());
                    message.packet().write(out);
                })
                .decoder(in -> new Edit(in.readLong(), new ServerboundEditBookPacket(in)))
                .consumerMainThread((message, context) -> edit(context.get().getSender(), message)).add();
    }

    public static void setReceiver(Consumer<Reply> handler) {
        receiver = handler;
    }

    public static boolean open(Connection connection, long token, CarriedBooks.Entry book) {
        if (!connection.isMemoryConnection() && !CHANNEL.isRemotePresent(connection)) return false;
        CHANNEL.sendToServer(new Open(token, book.address(), book.key()));
        return true;
    }

    public static void save(long token, ServerboundEditBookPacket packet) {
        CHANNEL.sendToServer(new Edit(token, packet));
    }

    private static void open(ServerPlayer player, Open request) {
        if (player == null) return;
        EDITING.remove(player.connection);
        CarriedBooks.Owned owned = CarriedBooks.resolve(player, request.address());
        if (owned == null || !request.key().equals(CarriedBooks.key(owned.stack()))
                || player.isSpectator() || !player.isAlive() || player.isUsingItem()
                || player.getCooldowns().isOnCooldown(owned.stack().getItem())
                || !owned.stack().isItemEnabled(player.level().enabledFeatures())) {
            reply(player, request.token(), false, ItemStack.EMPTY);
            return;
        }

        player.resetLastActionTime();
        ItemStack before = owned.stack().copy();
        boolean signed = before.is(Items.WRITTEN_BOOK);
        var use = BookHand.with(player, owned.stack(), hand -> {
            if (ForgeHooks.onItemRightClick(player, InteractionHand.MAIN_HAND) != null) {
                reply(player, request.token(), false, ItemStack.EMPTY);
                return null;
            }
            if (!signed) {
                if (before.is(Items.WRITABLE_BOOK)) EDITING.put(player.connection, new EditSession(request.token(), owned));
                // Queue client-side activation before any native packet the server-side item use sends.
                reply(player, request.token(), true, ItemStack.EMPTY);
            }
            return useNative(player, hand);
        });

        if (use == null) return;
        ItemStack result = use.getObject();
        if ((result != owned.stack() || !ItemStack.matches(before, result)) && owned.save(result)) {
            player.getInventory().setChanged();
        }
        // A client-side guide can return PASS on the server. An explicit denial does not count.
        if (use.getResult() != InteractionResult.FAIL) CarriedGuideOpened.post(player, before);
        if (signed) {
            reply(player, request.token(), result.is(Items.WRITTEN_BOOK), result.is(Items.WRITTEN_BOOK) ? result : ItemStack.EMPTY);
        }
    }

    private static void reply(ServerPlayer player, long token, boolean allowed, ItemStack signed) {
        CHANNEL.sendTo(new Reply(token, allowed, signed), player.connection.connection, NetworkDirection.PLAY_TO_CLIENT);
    }

    public static ItemStack use(Player player, BookHand hand) {
        return useNative(player, hand).getObject();
    }

    private static InteractionResultHolder<ItemStack> useNative(Player player, BookHand hand) {
        ItemStack before = hand.stack();
        boolean wasUsing = player.isUsingItem();
        try {
            var result = before.use(player.level(), player, InteractionHand.MAIN_HAND);
            if (result.getObject() == before && hand.stack() != before) {
                return new InteractionResultHolder<>(result.getResult(), hand.stack());
            }
            return result;
        } finally {
            hand.finishUse(player, wasUsing);
        }
    }

    private static void edit(ServerPlayer player, Edit message) {
        if (player == null) return;
        var session = EDITING.get(player.connection);
        if (session == null || session.token() != message.token()) return;
        EDITING.remove(player.connection);
        var packet = message.packet();
        var text = new ArrayList<String>();
        packet.getTitle().ifPresent(text::add);
        packet.getPages().stream().limit(100).forEach(text::add);
        var editor = (BookTextAccess) player.connection;
        editor.auram$filterCarriedBook(text).thenAcceptAsync(filtered -> {
            var current = CarriedBooks.resolve(player, session.book().address());
            if (player.hasDisconnected() || !session.book().isSameCopy(current) || !current.stack().is(Items.WRITABLE_BOOK)) return;
            ItemStack result = current.stack();
            if (packet.getTitle().isPresent()) {
                result = sign(player, editor, result, filtered);
            } else {
                editor.auram$writeCarriedBook(filtered, java.util.function.UnaryOperator.identity(), result);
            }
            if (current.save(result)) player.getInventory().setChanged();
        }, player.server);
    }

    private static ItemStack sign(ServerPlayer player, BookTextAccess editor, ItemStack unsigned, List<FilteredText> filtered) {
        ItemStack signed = new ItemStack(Items.WRITTEN_BOOK);
        if (unsigned.hasTag()) signed.setTag(unsigned.getTag().copy());
        var tag = signed.getOrCreateTag();
        var title = filtered.get(0);
        tag.putString("author", player.getName().getString());
        tag.putString("title", player.isTextFilteringEnabled() ? title.filteredOrEmpty() : title.raw());
        if (!player.isTextFilteringEnabled()) tag.putString("filtered_title", title.filteredOrEmpty());
        editor.auram$writeCarriedBook(filtered.subList(1, filtered.size()),
                page -> Component.Serializer.toJson(Component.literal(page)), signed);
        return signed;
    }
}
