package art.arcane.auram.client.menu;

import art.arcane.auram.books.BookHand;
import art.arcane.auram.books.BookLibraryNetwork;
import art.arcane.auram.books.BookNetwork;
import art.arcane.auram.books.CarriedBooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.fml.ModList;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class BookLibraryClient {
    private static final Map<String, ItemStack> BOOKS = new LinkedHashMap<>();
    private static final Map<UUID, ItemStack> HELD = new HashMap<>();
    private static ClientLevel heldLevel;
    private static Request request;
    private static Reader reader;
    private static long nextToken;

    private BookLibraryClient() {}

    static boolean available(LocalPlayer player) {
        return BookLibraryNetwork.available(player.connection.getConnection());
    }

    static Map<String, ItemStack> books() {
        return BOOKS;
    }

    static void preview(BookLibraryNetwork.Preview message) {
        if (message.stack().isEmpty()) BOOKS.remove(message.key());
        else BOOKS.put(message.key(), message.stack());
        if (Minecraft.getInstance().screen instanceof BooksScreen screen) screen.libraryChanged();
    }

    static void held(BookLibraryNetwork.Held message) {
        var level = Minecraft.getInstance().level;
        if (heldLevel != level) {
            HELD.clear();
            heldLevel = level;
        }
        if (message.stack().isEmpty()) HELD.remove(message.reader());
        else HELD.put(message.reader(), message.stack());
    }

    public static ItemStack visibleBook(LivingEntity entity) {
        return entity.level() == heldLevel ? HELD.get(entity.getUUID()) : null;
    }

    static void forget(Player player) {
        if (player.level() == heldLevel) HELD.remove(player.getUUID());
    }

    static void open(Minecraft client, String key, ItemStack preview, BookPreferences preferences) {
        LocalPlayer player = client.player;
        if (player == null || !available(player)) return;
        if (preview.is(Items.WRITABLE_BOOK)) {
            var original = CarriedBooks.list(player).get(key);
            if (original != null) {
                CarriedBookOpening.open(client, original, preferences);
                return;
            }
        }
        closeReader(client);
        long token = ++nextToken;
        request = new Request(token, player, key, preferences, System.nanoTime() + 5_000_000_000L);
        BookLibraryNetwork.requestOpen(token, key);
        client.setScreen(null);
    }

    public static ItemStack waitingNativeBook() {
        var client = Minecraft.getInstance();
        return reader != null && reader.screen == null && client.screen == null && reader.player == client.player
                && System.nanoTime() < reader.expires ? reader.book : ItemStack.EMPTY;
    }

    static void opened(BookLibraryNetwork.Opened message) {
        var client = Minecraft.getInstance();
        var pending = request;
        if (pending == null || pending.token() != message.token()) {
            if (reader != null && reader.token == message.token() && message.stack().isEmpty()) closeReader(client);
            return;
        }
        request = null;
        if (client.player != pending.player() || client.screen != null) return;
        ItemStack book = message.stack();
        if (book.isEmpty()) {
            pending.player().displayClientMessage(Component.translatable("gui.auram.menu.book_unavailable"), false);
            return;
        }
        AuramMenu.openNativeBook(() -> {
            if (book.is(Items.WRITTEN_BOOK) || book.is(Items.WRITABLE_BOOK)) {
                client.setScreen(new BookViewScreen(BookViewScreen.BookAccess.fromItem(book)));
            } else if (!ModList.get().isLoaded("witchery") || !WitcheryBooks.openVampireGuide(book)) {
                BookHand.with(pending.player(), book, hand -> {
                    if (ForgeHooks.onItemRightClick(pending.player(), InteractionHand.MAIN_HAND) == null
                            && (!ModList.get().isLoaded("hexerei") || !HexereiBookScreen.open(client, hand.stack()))) {
                        BookNetwork.use(pending.player(), hand);
                    }
                    return null;
                });
            }
        });
        reader = new Reader(pending, book, client.screen);
        if (reader.screen != null) reader.activate();
    }

    static void tick() {
        var client = Minecraft.getInstance();
        if (heldLevel != client.level) {
            HELD.clear();
            heldLevel = client.level;
        }
        long now = System.nanoTime();
        if (request != null && (request.player() != client.player || request.deadline() < now)) request = null;
        if (reader == null) return;
        if (reader.player != client.player || !reader.player.isAlive()) {
            closeReader(client);
        } else if (reader.screen == null) {
            if (client.screen != null && !AuramMenu.hasTabs(client.screen)) {
                reader.screen = client.screen;
                reader.activate();
            } else if (reader.expires < now || client.screen != null) {
                closeReader(client);
            }
        } else if (!reader.follows(client.screen)) {
            closeReader(client);
        } else {
            reader.screen = client.screen;
            if (++reader.ticks >= 20) {
                reader.ticks = 0;
                BookLibraryNetwork.reading(reader.token, true);
            }
        }
    }

    private static void closeReader(Minecraft client) {
        if (reader != null && client.player != null && available(client.player)) {
            BookLibraryNetwork.reading(reader.token, false);
        }
        reader = null;
    }

    static void disconnect() {
        request = null;
        reader = null;
        BOOKS.clear();
        HELD.clear();
        heldLevel = null;
    }

    private static final class WitcheryBooks {
        static boolean openVampireGuide(ItemStack book) {
            if (!(book.getItem() instanceof art.arcane.witchery.item.VampireBookItem)) return false;
            art.arcane.witchery.client.VampireBookScreen.open(book, -1);
            return true;
        }
    }

    private record Request(long token, LocalPlayer player, String key, BookPreferences preferences, long deadline) {}

    private static final class Reader {
        private final long token;
        private final LocalPlayer player;
        private final ItemStack book;
        private final Request request;
        private final long expires = System.nanoTime() + 1_000_000_000L;
        private Screen screen;
        private int ticks;

        private Reader(Request request, ItemStack book, Screen screen) {
            this.request = request;
            this.token = request.token();
            this.player = request.player();
            this.book = book;
            this.screen = screen;
        }

        private boolean follows(Screen next) {
            if (screen == next) return true;
            if (next == null || AuramMenu.hasTabs(next)) return false;
            String currentPackage = screen.getClass().getPackageName();
            return !currentPackage.startsWith("net.minecraft") && currentPackage.equals(next.getClass().getPackageName());
        }

        private void activate() {
            request.preferences().opened(request.key());
            BookLibraryNetwork.reading(token, true);
        }
    }
}
