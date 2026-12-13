package art.arcane.auram.client.creative;

import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenCustomHashMap;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.CreativeModeTabRegistry;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

final class CreativeTabFilter {
    record Entry(CreativeModeTab tab, String owner, String keywords) {}

    private static final Hash.Strategy<ItemStack> STACK = new Hash.Strategy<>() {
        public int hashCode(ItemStack s) {
            return s == null ? 0 : 31 * s.getItem().hashCode() + Objects.hashCode(s.getTag());
        }
        public boolean equals(ItemStack a, ItemStack b) {
            return a == b || a != null && b != null && ItemStack.isSameItemSameTags(a, b);
        }
    };

    private final List<Entry> entries = new ArrayList<>();
    private Map<ItemStack, BitSet> membership;
    private BitSet jeiMatches;
    private String jeiText = "";
    private long jeiRevision = -1;
    private BitSet creativeMatches;
    private boolean creativeDirty = true;
    private String modText;
    private List<Entry> visible = List.of();

    CreativeTabFilter() {
        for (var tab : CreativeModeTabRegistry.getSortedCreativeModeTabs()) {
            if (!tab.shouldDisplay()) continue;
            var key = CreativeModeTabRegistry.getName(tab);
            if (key == null) continue;
            String id = key.getNamespace();
            String mod = ModList.get().getModContainerById(id)
                .map(c -> c.getModInfo().getDisplayName()).orElse(id);
            entries.add(new Entry(tab, mod, (id + " " + mod + " " + tab.getDisplayName().getString())
                .toLowerCase(Locale.ROOT)));
        }
    }

    void creativeChanged() { creativeDirty = true; }

    List<Entry> filter(String mod, boolean creativeActive, Collection<ItemStack> results) {
        String query = CreativeSidebar.jeiText.get();
        boolean jeiChanged = !query.equals(jeiText) || jeiRevision != CreativeSidebar.jeiRevision;
        if (jeiChanged) {
            jeiText = query;
            jeiRevision = CreativeSidebar.jeiRevision;
            jeiMatches = query.isBlank() ? null : matches(CreativeSidebar.jeiResults.get());
        }
        boolean changed = creativeActive ? creativeDirty || creativeMatches == null : creativeMatches != null;
        if (changed) creativeMatches = creativeActive ? matches(results) : null;
        creativeDirty = false;
        if (jeiChanged || changed || !mod.equals(modText)) {
            modText = mod;
            String needle = mod.strip().toLowerCase(Locale.ROOT);
            var filtered = new ArrayList<Entry>();
            for (int i = 0; i < entries.size(); i++) {
                var e = entries.get(i);
                if ((jeiMatches == null || jeiMatches.get(i)) && (creativeMatches == null || creativeMatches.get(i))
                        && e.keywords.contains(needle)) filtered.add(e);
            }
            visible = filtered;
        }
        return visible;
    }

    private BitSet matches(Collection<ItemStack> results) {
        if (membership == null) {
            membership = new Object2ObjectOpenCustomHashMap<>(STACK);
            for (int i = 0; i < entries.size(); i++) {
                for (ItemStack stack : entries.get(i).tab.getDisplayItems()) {
                    membership.computeIfAbsent(stack, ignored -> new BitSet()).set(i);
                }
            }
        }
        BitSet matches = new BitSet();
        for (ItemStack stack : results) {
            BitSet tabs = membership.get(stack);
            if (tabs != null) matches.or(tabs);
        }
        return matches;
    }
}
