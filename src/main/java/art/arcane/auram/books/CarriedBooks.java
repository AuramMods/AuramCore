package art.arcane.auram.books;

import com.google.common.hash.Hashing;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public final class CarriedBooks {
    static final int NAME_LIMIT = 128;
    private static final String CONTENTS = "akashictome:data";
    private static final String ORIGINAL_NAME = "akashictome:displayName";
    private static final String MORPHED = "akashictome:is_morphing";
    private static final String[] IDENTITY_FIELDS = {"patchouli:book", "modonomicon:book_id", "guideId",
            "title", "author", "pages"};
    private static final String DEFINED_MOD = "akashictome:definedMod";
    private static final ResourceLocation TOME = new ResourceLocation("akashictome", "tome");
    private static final TagKey<Item> GUIDE_BOOKS =
            TagKey.create(Registries.ITEM, new ResourceLocation("auram", "guide_books"));

    private CarriedBooks() {}

    public record Address(String curiosSlot, int index, String member) {}
    public record Entry(Address address, String key, ItemStack stack) {}

    record Owned(Address address, ItemStack root, CompoundTag serializedMember, ItemStack stack,
                 Supplier<ItemStack> slot, Consumer<ItemStack> replace) {
        boolean save(ItemStack result) {
            if (slot.get() != root) return false;
            if (serializedMember != null) {
                CompoundTag storage = contents(root);
                if (storage == null || storage.get(address.member()) != serializedMember) return false;
                if (result.isEmpty()) storage.remove(address.member());
                else storage.put(address.member(), result.save(new CompoundTag()));
            } else if (result != root || result.isEmpty()) {
                replace.accept(result.isEmpty() ? ItemStack.EMPTY : result);
            }
            return true;
        }

        boolean isSameCopy(Owned current) {
            return current != null && root == current.root && serializedMember == current.serializedMember;
        }
    }

    public static Map<String, Entry> list(Player player) {
        Map<String, Entry> books = new LinkedHashMap<>();
        var inventory = player.getInventory();
        for (int index = 0; index < inventory.getContainerSize(); index++) {
            add(books, new Address("", index, ""), inventory.getItem(index));
        }
        if (ModList.get().isLoaded("curios")) {
            CuriosBooks.visit(player, (id, stacks) -> {
                for (int index = 0; index < stacks.getSlots(); index++) {
                    add(books, new Address(id, index, ""), stacks.getStackInSlot(index));
                }
            });
        }
        return books;
    }

    static Owned resolve(Player player, Address address) {
        int index = address.index();
        if (index < 0) return null;
        Supplier<ItemStack> slot;
        Consumer<ItemStack> replace;
        if (address.curiosSlot().isEmpty()) {
            var inventory = player.getInventory();
            if (index >= inventory.getContainerSize()) return null;
            slot = () -> inventory.getItem(index);
            replace = result -> inventory.setItem(index, result);
        } else {
            if (!ModList.get().isLoaded("curios")) return null;
            var stacks = CuriosBooks.slots(player, address.curiosSlot());
            if (stacks == null || index >= stacks.getSlots()) return null;
            slot = () -> stacks.getStackInSlot(index);
            replace = result -> stacks.setStackInSlot(index, result);
        }
        ItemStack root = slot.get();
        if (root.isEmpty()) return null;
        if (address.member().isEmpty()) {
            return isBook(root) ? new Owned(address, root, null, root, slot, replace) : null;
        }
        CompoundTag contents = contents(root);
        if (contents == null || !contents.contains(address.member(), Tag.TAG_COMPOUND)) return null;
        CompoundTag serialized = contents.getCompound(address.member());
        ItemStack member = ItemStack.of(serialized.copy());
        return member.isEmpty() || isTome(member) ? null : new Owned(address, root, serialized, member, slot, replace);
    }

    public static ItemStack carriedCopy(Player player, Entry entry) {
        Owned book = resolve(player, entry.address());
        return book != null && entry.key().equals(key(book.stack())) ? book.stack().copy() : ItemStack.EMPTY;
    }

    private static void add(Map<String, Entry> books, Address address, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (isBook(stack)) addBook(books, address, stack);
        CompoundTag contents = contents(stack);
        if (contents == null) return;
        for (String id : contents.getAllKeys().stream().sorted().toList()) {
            if (id.isEmpty() || id.length() > NAME_LIMIT || !contents.contains(id, Tag.TAG_COMPOUND)) continue;
            ItemStack member = ItemStack.of(contents.getCompound(id).copy());
            if (!member.isEmpty() && !isTome(member)) {
                addBook(books, new Address(address.curiosSlot(), address.index(), id), member);
            }
        }
    }

    static boolean canCapture(ItemStack stack) {
        return isBook(stack) || contents(stack) != null;
    }

    static Map<String, Entry> fromStack(ItemStack stack) {
        Map<String, Entry> books = new LinkedHashMap<>();
        add(books, new Address("", 0, ""), stack);
        return books;
    }

    static ItemStack snapshot(ItemStack stack) {
        ItemStack display = new ItemStack(stack.getItem());
        if (stack.hasTag()) display.setTag(stack.getTag().copy());
        stripTomeDisplay(display);
        return display;
    }

    private static void addBook(Map<String, Entry> books, Address address, ItemStack stack) {
        ItemStack display = snapshot(stack);
        String key = key(stack);
        books.putIfAbsent(key, new Entry(address, key, display));
    }

    private static boolean isTome(ItemStack stack) {
        return TOME.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    private static CompoundTag contents(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(CONTENTS, Tag.TAG_COMPOUND)) return null;
        return isTome(stack) || tag.getBoolean(MORPHED) ? tag.getCompound(CONTENTS) : null;
    }

    private static boolean isBook(ItemStack stack) {
        if (stack.isEmpty() || isTome(stack)) return false;
        if (stack.is(GUIDE_BOOKS) || JournalGuides.match(stack) != null) return true;
        var id = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (id == null || id.getNamespace().equals("minecraft")) {
            return stack.is(Items.WRITABLE_BOOK) || stack.is(Items.WRITTEN_BOOK);
        }
        if (stack.hasTag() && stack.getTag().getBoolean(MORPHED)) return true;
        String path = id.getPath();
        return path.equals("book") || path.equals("guide") || path.equals("manual") || path.equals("tome")
                || path.endsWith("_book") || path.endsWith("_manual") || path.endsWith("_guide")
                || path.endsWith("_codex") || path.endsWith("_lexicon") || path.endsWith("_notebook");
    }

    static boolean isTaggedGuide(ItemStack stack) {
        return stack.is(GUIDE_BOOKS);
    }

    public static String key(ItemStack stack) {
        return key(ForgeRegistries.ITEMS.getKey(stack.getItem()), stack.getTag());
    }

    static String key(ResourceLocation item, CompoundTag tag) {
        StringBuilder identity = new StringBuilder(String.valueOf(item));
        if (tag != null) {
            for (String field : IDENTITY_FIELDS) {
                if (tag.contains(field)) identity.append('\n').append(field).append('=').append(tag.get(field));
            }
            String name = originalName(tag);
            if (!name.isEmpty()) identity.append("\nname=").append(name);
        }
        return Hashing.sha256().hashString(identity, StandardCharsets.UTF_8).toString();
    }

    private static String originalName(CompoundTag tag) {
        if (tag.contains(ORIGINAL_NAME, Tag.TAG_COMPOUND)) return tag.getCompound(ORIGINAL_NAME).getString("text");
        if (tag.getBoolean(MORPHED)) return "";
        return tag.getCompound("display").getString("Name");
    }

    private static void stripTomeDisplay(ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null) return;
        if (tag.getBoolean(MORPHED)) {
            String original = originalName(tag);
            stack.resetHoverName();
            if (!original.isEmpty()) {
                try {
                    Component name = Component.Serializer.fromJson(original);
                    if (name != null) stack.setHoverName(name);
                } catch (com.google.gson.JsonParseException ignored) {
                    // A bad cosmetic name can fall back to the book's translated item name.
                }
            }
        }
        tag.remove(CONTENTS);
        tag.remove(MORPHED);
        tag.remove(ORIGINAL_NAME);
        tag.remove(DEFINED_MOD);
    }
}
