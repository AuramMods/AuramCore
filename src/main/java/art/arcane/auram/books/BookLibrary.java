package art.arcane.auram.books;

import art.arcane.auram.origin.OriginReset;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** World-owned records keyed by player UUID. No record participates in inventory or equipment. */
final class BookLibrary extends SavedData {
    private static final String SAVE_ID = "auram_book_library";
    private static final int MAX_BOOK_BYTES = 512 * 1024;
    private static final ResourceLocation PERITIA = new ResourceLocation("bloodmagic", "experiencebook");
    private static final ResourceLocation PATCHOULI_BOOK = new ResourceLocation("patchouli", "guide_book");
    private static final ResourceLocation MODONOMICON_BOOK = new ResourceLocation("modonomicon", "modonomicon");
    private static final ResourceLocation WITCHERY_VAMPIRE_BOOK = new ResourceLocation("witchery", "vampirebook");

    private final CompoundTag players;
    private final Map<UUID, Integer> revisions = new HashMap<>();

    private BookLibrary() {
        this(new CompoundTag());
    }

    private BookLibrary(CompoundTag players) {
        this.players = players;
    }

    static BookLibrary get(ServerPlayer player) {
        return player.server.overworld().getDataStorage()
                .computeIfAbsent(tag -> new BookLibrary(tag.getCompound("players")), BookLibrary::new, SAVE_ID);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.put("players", players.copy());
        return tag;
    }

    void refresh(ServerPlayer player) {
        if (player instanceof FakePlayer || OriginReset.pending(player)) return;
        var books = books(player);
        boolean changed = capture(books, CarriedBooks.list(player));
        var missing = new ArrayList<JournalGuides.Guide>();
        for (var guide : JournalGuides.guides()) {
            if (guide.installed() && !books.contains(guide.key())) missing.add(guide);
        }
        for (var guide : JournalGuides.earned(player, missing)) {
            changed |= store(books, guide.key(), guide.template(), false);
        }
        if (changed) changed(player, books);
    }

    void capture(ServerPlayer player, ItemStack stack) {
        if (player instanceof FakePlayer || OriginReset.pending(player)) return;
        var books = books(player);
        if (capture(books, CarriedBooks.fromStack(stack))) changed(player, books);
    }

    void grantGuides(ServerPlayer player, Set<ResourceLocation> skills) {
        if (player instanceof FakePlayer || OriginReset.pending(player)) return;
        var books = books(player);
        boolean changed = false;
        for (var guide : JournalGuides.guides()) {
            if (skills.contains(guide.skill()) && guide.installed()) {
                changed |= store(books, guide.key(), guide.template(), false);
            }
        }
        if (changed) changed(player, books);
    }

    private boolean capture(CompoundTag books, Map<String, CarriedBooks.Entry> carried) {
        boolean changed = false;
        for (var entry : carried.values()) {
            ItemStack stack = entry.stack();
            var guide = JournalGuides.match(stack);
            if (!readable(stack)) continue;
            changed |= store(books, guide == null ? entry.key() : guide.key(), stack, true);
        }
        return changed;
    }

    private boolean store(CompoundTag books, String key, ItemStack stack, boolean copy) {
        var old = books.getCompound(key);
        if (!old.isEmpty() && (!copy || old.getBoolean("copied") && !hasNewWitcheryPages(old, stack))) return false;
        if (stack.hasTag() && stack.getTag().sizeInBytes() > MAX_BOOK_BYTES) return false;
        var record = new CompoundTag();
        record.put("book", stack.save(new CompoundTag()));
        record.putBoolean("copied", copy);
        books.put(key, record);
        return true;
    }

    private static boolean hasNewWitcheryPages(CompoundTag previous, ItemStack stack) {
        return WITCHERY_VAMPIRE_BOOK.equals(ForgeRegistries.ITEMS.getKey(stack.getItem())) && stack.hasTag()
                && stack.getTag().getInt("VampireBookPages") > previous.getCompound("book")
                        .getCompound("tag").getInt("VampireBookPages");
    }

    private void changed(ServerPlayer player, CompoundTag books) {
        players.put(player.getStringUUID(), books);
        revisions.merge(player.getUUID(), 1, Integer::sum);
        setDirty();
    }

    void reset(ServerPlayer player) {
        players.remove(player.getStringUUID());
        revisions.merge(player.getUUID(), 1, Integer::sum);
        setDirty();
        save(player.server.getWorldPath(LevelResource.ROOT).resolve("data").resolve(SAVE_ID + ".dat").toFile());
    }

    int revision(ServerPlayer player) {
        return revisions.getOrDefault(player.getUUID(), 0);
    }

    ItemStack read(ServerPlayer player, String key) {
        return read(books(player), key);
    }

    Map<String, ItemStack> previews(ServerPlayer player) {
        var result = new LinkedHashMap<String, ItemStack>();
        var books = books(player);
        for (String key : books.getAllKeys()) {
            var stack = read(books, key);
            if (stack.isEmpty()) continue;
            if (stack.hasTag()) {
                stack.getTag().remove("pages");
                stack.getTag().remove("filtered_pages");
            }
            result.put(key, stack);
        }
        return result;
    }

    private static ItemStack read(CompoundTag books, String key) {
        // ItemStack.of retains the supplied item tag. Readers and previews get independent copies.
        var stack = ItemStack.of(books.getCompound(key).getCompound("book").copy());
        return readable(stack) ? stack : ItemStack.EMPTY;
    }

    private CompoundTag books(ServerPlayer player) {
        return players.getCompound(player.getStringUUID());
    }

    private static boolean readable(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.WRITTEN_BOOK) || stack.is(Items.WRITABLE_BOOK)) return true;
        var item = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (PERITIA.equals(item)) return false;
        var guide = JournalGuides.match(stack);
        if (guide != null) return guide.installed();
        if (!CarriedBooks.isTaggedGuide(stack)) return false;
        if (PATCHOULI_BOOK.equals(item)) return hasGuideId(stack, "patchouli:book");
        if (MODONOMICON_BOOK.equals(item)) return hasGuideId(stack, "modonomicon:book_id");
        return true;
    }

    private static boolean hasGuideId(ItemStack stack, String tag) {
        if (!stack.hasTag()) return false;
        var id = ResourceLocation.tryParse(stack.getTag().getString(tag));
        return id != null && !id.getPath().isEmpty() && ModList.get().isLoaded(id.getNamespace());
    }
}
