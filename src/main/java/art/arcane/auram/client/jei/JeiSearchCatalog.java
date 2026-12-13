package art.arcane.auram.client.jei;

import art.arcane.auram.join.JoinSnapshots;
import com.mojang.logging.LogUtils;
import mezz.jei.common.Internal;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.forge.ForgeTypes;
import mezz.jei.common.util.StringUtil;
import mezz.jei.common.util.Translator;
import mezz.jei.forge.platform.FluidHelper;
import mezz.jei.gui.ingredients.IngredientFilter;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackResources;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fml.ModList;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public final class JeiSearchCatalog {
    private static final String FILE = "jei-search-documents.v1.gz";
    private static JeiSearchDocuments prepared;
    private static IngredientFilter active;
    private static boolean rebuild;
    private static long revision;

    static long revision() { return revision; }
    private static CompletableFuture<Void> writes = CompletableFuture.completedFuture(null);

    private JeiSearchCatalog() {}

    static JeiSearchDocuments prepared() { return prepared; }

    private static void prepare() {
        String context = context();
        Map<JeiSearchDocuments.Id, Map<Character, Set<String>>> docs;
        boolean cold = false;
        try (var in = JeiTitleIndexFile.read(FILE)) {
            docs = JeiSearchDocuments.read(in, context);
            if (in.read() != -1) throw new IOException("Trailing JEI catalog data");
        } catch (IOException | RuntimeException e) {
            docs = new LinkedHashMap<>();
            cold = true;
        }
        // A fresh installation has the pack's static item/fluid registries before plugins
        // register with a world. The saved catalog adds exact plugin types, aliases and subtypes.
        StaticIngredientTooltips.prepare();
        var itemTags = tagsByIngredient(Registries.ITEM);
        var blockTags = tagsByIngredient(Registries.BLOCK);
        var fluidTags = tagsByIngredient(Registries.FLUID);
        boolean blockLookup = Internal.getOptionalJeiClientConfigs().map(c -> c.getClientConfig().isLookupBlockTagsEnabled()).orElse(true);
        var items = BuiltInRegistries.ITEM;
        for (var id : items.keySet()) {
            var key = new JeiSearchDocuments.Id(VanillaTypes.ITEM_STACK.getUid(), id.toString());
            if (!docs.containsKey(key)) {
                var item = items.get(id);
                try {
                    var fields = seed(id, Component.translatable(item.getDescriptionId()).getString(), StaticIngredientTooltips.hints(item));
                    Set<String> tags = new HashSet<>(itemTags.getOrDefault(id, Set.of()));
                    if (blockLookup && item instanceof BlockItem block) tags.addAll(blockTags.getOrDefault(
                            BuiltInRegistries.BLOCK.getKey(block.getBlock()), Set.of()));
                    fields.put('$', tags);
                    docs.put(key, fields);
                } catch (RuntimeException | LinkageError ignored) {
                    // World-dependent descriptions use the registered live ingredient.
                }
            }
        }
        var fluids = BuiltInRegistries.FLUID;
        var helper = new FluidHelper();
        for (var id : fluids.keySet()) {
            var fluid = fluids.get(id);
            if (fluid == Fluids.EMPTY) continue;
            var key = new JeiSearchDocuments.Id(ForgeTypes.FLUID_STACK.getUid(), "fluid:" + id);
            if (!docs.containsKey(key)) {
                try {
                    var fields = seed(id, helper.getDisplayName(new FluidStack(fluid, FluidType.BUCKET_VOLUME)).getString(), List.of());
                    fields.put('$', fluidTags.getOrDefault(id, Set.of()));
                    docs.put(key, fields);
                } catch (RuntimeException | LinkageError ignored) {
                    // Some mod fluid providers require a level. JEI will register them live.
                }
            }
        }
        prepared = new JeiSearchDocuments(docs);
        if (cold) save(context, docs);
        LogUtils.getLogger().info("Prepared JEI search postings for {} typed ingredient IDs", docs.size());
    }

    private static Map<ResourceLocation, Set<String>> tagsByIngredient(ResourceKey<? extends Registry<?>> registry) {
        Map<ResourceLocation, Set<String>> tags = new HashMap<>();
        JoinSnapshots.portableTagMembers(registry).forEach((tag, members) -> {
            for (var member : members) tags.computeIfAbsent(member, ignored -> new HashSet<>()).add(tag.getPath());
        });
        return tags;
    }

    private static Map<Character, Set<String>> seed(ResourceLocation id, String display, List<Component> hints) {
        JeiTooltipTerms.prepare(java.util.List.of(display, id.toString()));
        String name = Translator.toLowercaseWithLocale(StringUtil.removeChatFormatting(display));
        String modName = ModList.get().getModContainerById(id.getNamespace())
                .map(mod -> mod.getModInfo().getDisplayName()).orElse(id.getNamespace());
        Map<Character, Set<String>> fields = new HashMap<>();
        fields.put((char) 0, Set.of(name));
        fields.put('&', Set.of(id.toString()));
        fields.put('@', Set.of(modName.toLowerCase(Locale.getDefault()).replaceAll("\\s", "")));
        var tooltip = JeiTooltipTerms.extract(List.copyOf(hints));
        tooltip.addAll(java.util.Arrays.asList(name.split(" ")));
        if (Internal.getOptionalJeiClientConfigs().map(c -> c.getIngredientFilterConfig().getSearchAdvancedTooltips()).orElse(false)) {
            tooltip.add(id.toString());
        }
        tooltip.remove(name);
        tooltip.remove(modName.toLowerCase(Locale.ENGLISH));
        tooltip.remove(id.getNamespace());
        tooltip.remove(id.getPath());
        fields.put('#', tooltip);
        return fields;
    }

    private static String context() {
        var client = Minecraft.getInstance();
        return client.getLanguageManager().getSelected() + "|" + Locale.getDefault().toLanguageTag()
                + "|" + client.options.advancedItemTooltips + "|"
                + client.getResourceManager().listPacks().map(PackResources::packId).toList();
    }

    public static void ready(IngredientFilter filter, JeiSearchBinding binding) {
        rebuild = binding != null && binding.revision() != revision;
        active = filter;
        if (binding == null) return;
        var docs = binding.snapshot();
        if (docs.isEmpty()) return;
        if (prepared == null || !prepared.rows.equals(docs)) save(context(), docs);
    }

    private static void save(String context, Map<JeiSearchDocuments.Id, Map<Character, Set<String>>> docs) {
        writes = writes.handle((done, error) -> null).thenRunAsync(() -> {
            try {
                JeiTitleIndexFile.write(FILE, out -> JeiSearchDocuments.write(out, context, docs));
            } catch (IOException | RuntimeException e) {
                LogUtils.getLogger().debug("Could not save JEI search documents", e);
            }
        }, Util.ioPool());
    }

    public static void invalidate() {
        prepared = null;
        revision++;
        rebuild = true;
    }

    @SubscribeEvent
    public static void tags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
            revision++;
            if (active != null) rebuild = true;
        }
    }

    @SubscribeEvent
    public static void afterTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            // clearLevel opens the title before the integrated server finishes restoring Forge registries.
            if (mc.screen instanceof TitleScreen && mc.getOverlay() == null) {
                if (prepared == null) prepare();
                PreparedJeiPlugins.prepare();
            }
            return;
        }
        if (!rebuild || active == null || JeiStartWork.hasPendingStartup()) return;
        rebuild = false;
        if (prepared == null) prepare();
        active.rebuildItemFilter();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        active = null;
        rebuild = false;
        prepared = null;
    }
}
