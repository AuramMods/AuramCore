package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import art.arcane.auram.mixin.jei.CreativeTabAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.InstrumentTags;
import net.minecraft.tags.PaintingVariantTags;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.IdMappingEvent;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class StaticCreativeCategories {
    private static final Set<ResourceKey<CreativeModeTab>> LITERAL_TABS = Set.of(CreativeModeTabs.BUILDING_BLOCKS,
            CreativeModeTabs.COLORED_BLOCKS, CreativeModeTabs.NATURAL_BLOCKS, CreativeModeTabs.REDSTONE_BLOCKS,
            CreativeModeTabs.SPAWN_EGGS);
    private static final Map<CreativeModeTab, Base[]> prepared = new IdentityHashMap<>();
    private static boolean ready;

    private StaticCreativeCategories() {}

    @SubscribeEvent
    public static void atTitle(TickEvent.ClientTickEvent event) {
        if (ready || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof TitleScreen) || mc.getOverlay() != null || mc.level != null) return;
        ready = true;
        var lookup = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var params = new CreativeModeTab.ItemDisplayParameters(FeatureFlags.DEFAULT_FLAGS, false, lookup);
        for (var tab : CreativeModeTabs.allTabs()) {
            if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
            var generator = ((CreativeTabAccess) tab).auram$generator();
            var host = generator.getClass().getNestHost();
            var key = BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(tab).orElseThrow();
            boolean literal = host == CreativeModeTabs.class && LITERAL_TABS.contains(key);
            boolean auram = host == Auram.class && tab == Auram.AURAM_TAB.get();
            boolean variant = host == CreativeModeTabs.class && (key == CreativeModeTabs.FUNCTIONAL_BLOCKS
                    || key == CreativeModeTabs.OP_BLOCKS || key == CreativeModeTabs.TOOLS_AND_UTILITIES
                    || key == CreativeModeTabs.COMBAT);
            if (!literal && !auram && !variant && !LiteralTabGenerator.matches(generator)) continue;
            try {
                Base normal = capture(generator, params, variant ? key : null);
                Base operator = key == CreativeModeTabs.OP_BLOCKS ? capture(generator,
                        new CreativeModeTab.ItemDisplayParameters(params.enabledFeatures(), true, lookup), key) : normal;
                prepared.put(tab, new Base[]{normal, operator});
            } catch (RuntimeException | LinkageError ignored) {
                // A generator that needs a live context stays on the original Forge path.
            }
        }
    }

    private static Base capture(CreativeModeTab.DisplayItemsGenerator generator, CreativeModeTab.ItemDisplayParameters params,
                                ResourceKey<CreativeModeTab> variant) {
        List<Entry> entries = new ArrayList<>();
        generator.accept(params, new CreativeModeTab.Output() {
            @Override public void accept(ItemLike item) {
                accept(item, CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS);
            }

            @Override public void accept(ItemLike item, CreativeModeTab.TabVisibility visibility) {
                entries.add(new Entry(BuiltInRegistries.ITEM.getKey(item.asItem()), null, visibility));
            }

            @Override public void accept(ItemStack stack, CreativeModeTab.TabVisibility visibility) {
                entries.add(new Entry(BuiltInRegistries.ITEM.getKey(stack.getItem()), stack.save(new CompoundTag()), visibility));
            }
        });
        return new Base(generator, variant, inputs(variant, params), entries);
    }

    private static List<?> inputs(ResourceKey<CreativeModeTab> key, CreativeModeTab.ItemDisplayParameters params) {
        if (key == CreativeModeTabs.COMBAT) {
            return params.holders().lookup(Registries.POTION).stream().flatMap(lookup -> lookup.listElements())
                    .map(Holder.Reference::key).toList();
        }
        if (key == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            return params.holders().lookup(Registries.INSTRUMENT).flatMap(lookup -> lookup.get(InstrumentTags.GOAT_HORNS))
                    .stream().flatMap(set -> set.stream()).map(Holder::unwrapKey).toList();
        }
        if (key == CreativeModeTabs.FUNCTIONAL_BLOCKS || (key == CreativeModeTabs.OP_BLOCKS && params.hasPermissions())) {
            return params.holders().lookup(Registries.PAINTING_VARIANT).stream().flatMap(lookup -> lookup.listElements())
                    .filter(holder -> holder.is(PaintingVariantTags.PLACEABLE) == (key == CreativeModeTabs.FUNCTIONAL_BLOCKS))
                    .map(holder -> new Painting(holder.key().location(), holder.value().getWidth(), holder.value().getHeight()))
                    .toList();
        }
        return List.of();
    }

    static CreativeModeTab.DisplayItemsGenerator generator(CreativeModeTab tab,
            CreativeModeTab.DisplayItemsGenerator original, CreativeModeTab.ItemDisplayParameters params) {
        var variants = prepared.get(tab);
        if (variants == null) return original;
        Base base = variants[params.hasPermissions() ? 1 : 0];
        if (base.original != original || (base.variant != null && (!params.enabledFeatures().equals(FeatureFlags.DEFAULT_FLAGS)
                || !base.inputs.equals(inputs(base.variant, params))))) return original;
        return (live, output) -> {
            for (Entry entry : base.entries) {
                if (entry.stack == null) output.accept(BuiltInRegistries.ITEM.get(entry.item), entry.visibility);
                else output.accept(ItemStack.of(entry.stack.copy()), entry.visibility);
            }
        };
    }

    @SubscribeEvent
    public static void registryMapping(IdMappingEvent event) {
        var items = BuiltInRegistries.ITEM.key().location();
        if (!event.getRegistries().contains(items) || event.getRemaps(items).isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client != null) client.execute(StaticCreativeCategories::resourcesChanged);
    }

    public static void resourcesChanged() {
        ready = false;
        prepared.clear();
        CreativeCategoryContents.invalidate();
    }

    private record Base(CreativeModeTab.DisplayItemsGenerator original, ResourceKey<CreativeModeTab> variant,
                        List<?> inputs, List<Entry> entries) {}
    private record Painting(ResourceLocation key, int width, int height) {}
    private record Entry(ResourceLocation item, CompoundTag stack, CreativeModeTab.TabVisibility visibility) {}
}
