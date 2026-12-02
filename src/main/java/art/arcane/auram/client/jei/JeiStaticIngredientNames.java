package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import art.arcane.auram.mixin.jei.JeiTranslatorAccessor;
import com.mojang.logging.LogUtils;
import mezz.jei.common.util.StringUtil;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

import java.io.IOException;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class JeiStaticIngredientNames {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean ENABLED = !Boolean.getBoolean("auram.join.disableJeiScheduling");
    private static final String FILE = "jei-search-names.v1.gz";
    private static final int MAGIC = 0x4A534E31;
    private static final int MAX_NAMES = 100_000;
    private static CompletableFuture<Saved> onDisk;
    private static Warmup warmup;

    private JeiStaticIngredientNames() {}

    @SubscribeEvent
    public static void warmAtTitle(TickEvent.RenderTickEvent event) {
        if (!ENABLED || event.phase != TickEvent.Phase.END || !ModList.get().isLoaded("jei")) return;
        var client = Minecraft.getInstance();
        if (client.level != null || client.screen == null || client.getOverlay() != null) return;

        if (onDisk == null) onDisk = CompletableFuture.supplyAsync(JeiStaticIngredientNames::read, Util.ioPool());
        if (!onDisk.isDone()) return;
        Language language = Language.getInstance();
        Locale locale = JeiTranslatorAccessor.auram$localeSupplier().get();
        if (warmup == null || warmup.language != language || !warmup.locale.equals(locale)) {
            Saved saved = onDisk.getNow(Saved.EMPTY);
            warmup = new Warmup(language, locale, locale.toLanguageTag().equals(saved.locale) ? saved.names : Map.of());
        }
        if (warmup.items == null) return;
        long deadline = System.nanoTime() + 1_000_000L;
        do {
            if (!warmup.items.hasNext()) {
                Warmup done = warmup;
                done.items = null;
                LOGGER.info("Prepared {} static JEI search names at title ({} from disk)", done.names.size(), done.reused);
                if (!done.saved.equals(done.source) && done.saved.size() <= MAX_NAMES) {
                    Saved result = new Saved(done.locale.toLanguageTag(), Map.copyOf(done.saved));
                    onDisk = CompletableFuture.completedFuture(result);
                    CompletableFuture.runAsync(() -> write(result), Util.ioPool());
                }
                return;
            }
            warmup.add(warmup.items.next());
        } while (System.nanoTime() < deadline);
    }

    public static String searchName(ItemStack stack) {
        return warmup != null && warmup.language == Language.getInstance() && !stack.isEmpty() && !stack.hasTag()
                && warmup.locale.equals(JeiTranslatorAccessor.auram$localeSupplier().get()) ? warmup.names.get(stack.getItem()) : null;
    }

    private static Saved read() {
        try (var input = JeiTitleIndexFile.read(FILE)) {
            if (input.readInt() != MAGIC) return Saved.EMPTY;
            String locale = input.readUTF();
            int count = input.readInt();
            if (count < 0 || count > MAX_NAMES) return Saved.EMPTY;
            Map<String, Name> names = new HashMap<>();
            for (int i = 0; i < count; i++) names.put(input.readUTF(), new Name(input.readUTF(), input.readUTF()));
            return input.read() == -1 ? new Saved(locale, names) : Saved.EMPTY;
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("JEI persistent search names unavailable", e);
            return Saved.EMPTY;
        }
    }

    private static void write(Saved result) {
        try {
            JeiTitleIndexFile.write(FILE, output -> {
                output.writeInt(MAGIC);
                output.writeUTF(result.locale);
                output.writeInt(result.names.size());
                for (var entry : result.names.entrySet()) {
                    output.writeUTF(entry.getKey());
                    output.writeUTF(entry.getValue().translation);
                    output.writeUTF(entry.getValue().normalized);
                }
            });
        } catch (IOException | RuntimeException e) {
            LOGGER.debug("Could not store JEI persistent search names", e);
        }
    }

    private record Saved(String locale, Map<String, Name> names) {
        private static final Saved EMPTY = new Saved("", Map.of());
    }

    private record Name(String translation, String normalized) {}

    private static final class Warmup {
        private final Language language;
        private final Locale locale;
        private final Map<String, Name> source;
        private final Map<String, Name> saved = new HashMap<>();
        private final Map<Item, String> names = new IdentityHashMap<>();
        private Iterator<Item> items = BuiltInRegistries.ITEM.iterator();
        private int reused;

        private Warmup(Language language, Locale locale, Map<String, Name> source) {
            this.language = language;
            this.locale = locale;
            this.source = source;
        }

        private void add(Item item) {
            // Dynamic stack names and custom item classes use JEI's normal name resolver.
            if (item.getClass() != Item.class
                    && (item.getClass() != BlockItem.class || ((BlockItem) item).getBlock().getClass() != Block.class)) return;
            String key = item.getDescriptionId();
            String translation = language.getOrDefault(key);
            Name cached = source.get(key);
            Name name;
            if (cached != null && cached.translation.equals(translation)) {
                name = cached;
                reused++;
            } else {
                name = new Name(translation, StringUtil.removeChatFormatting(Component.translatable(key).getString()).toLowerCase(locale));
            }
            names.put(item, name.normalized);
            saved.put(key, name);
        }
    }
}
