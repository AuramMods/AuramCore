package art.arcane.auram.client.menu;

import art.arcane.auram.books.BookHand;
import art.arcane.auram.books.BookNetwork;
import art.arcane.auram.books.CarriedBooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.ModList;

final class CarriedBookOpening {
    private static long nextToken;
    private static Pending pending;

    private CarriedBookOpening() {}

    static void open(Minecraft client, CarriedBooks.Entry book, BookPreferences preferences) {
        LocalPlayer player = client.player;
        if (player == null) return;
        // Resolve again because the inventory can change while the menu is open.
        var current = CarriedBooks.list(player).get(book.key());
        if (current == null) {
            message(player, "book_missing");
            return;
        }
        long token = ++nextToken;
        pending = new Pending(token, player, book.key(), preferences);
        if (BookNetwork.open(player.connection.getConnection(), token, current)) {
            client.setScreen(null);
        } else {
            pending = null;
            message(player, "books_server");
        }
    }

    static void receive(BookNetwork.Reply reply) {
        var client = Minecraft.getInstance();
        var request = pending;
        if (request == null || request.token() != reply.token()) return;
        pending = null;
        if (request.player() != client.player || client.screen != null) return;
        if (!reply.allowed()) {
            message(request.player(), "book_unavailable");
            return;
        }
        if (!reply.signedBook().isEmpty()) {
            String updatedKey = CarriedBooks.key(reply.signedBook());
            request.preferences().replace(request.key(), updatedKey);
            request.preferences().opened(updatedKey);
            client.setScreen(new BookViewScreen(new BookViewScreen.WrittenBookAccess(reply.signedBook())));
        } else {
            var current = CarriedBooks.list(request.player()).get(request.key());
            if (current == null) return;
            var stack = CarriedBooks.carriedCopy(request.player(), current);
            if (stack.isEmpty()) return;
            AuramMenu.openNativeBook(() -> BookHand.with(request.player(), stack, hand -> {
                if (ForgeHooks.onItemRightClick(request.player(), InteractionHand.MAIN_HAND) == null) {
                    if (!ModList.get().isLoaded("hexerei") || !HexereiBookScreen.open(client, hand.stack())) {
                        BookNetwork.use(request.player(), hand);
                    }
                }
                return null;
            }));
            if (client.screen instanceof BookEditSession edit) edit.auram$setCarriedBookToken(reply.token());
            request.preferences().opened(request.key());
        }
    }

    static void disconnect() {
        pending = null;
    }

    private static void message(LocalPlayer player, String key) {
        player.displayClientMessage(Component.translatable("gui.auram.menu." + key), false);
    }

    private record Pending(long token, LocalPlayer player, String key, BookPreferences preferences) {}
}
