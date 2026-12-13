package art.arcane.auram.client.jei;

import art.arcane.auram.Auram;
import art.arcane.auram.mixin.jei.CreativeTabAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TagsUpdatedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

@Mod.EventBusSubscriber(modid = Auram.MODID, value = Dist.CLIENT)
public final class CreativeCategoryContents {
    private static final Map<CreativeModeTab, Shared[]> categories = new IdentityHashMap<>();
    private static CreativeModeTab current;
    private static CreativeModeTab.ItemDisplayParameters inventoryParameters;
    private static boolean forInventory;
    private static boolean inventoryInvalid;
    private static long generation;

    private CreativeCategoryContents() {}

    public static void inventory(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters params,
                                 Consumer<CreativeModeTab> build) {
        if (Minecraft.getInstance() == null || !Minecraft.getInstance().isSameThread()) {
            build.accept(tab);
            return;
        }
        inventoryParameters = params;
        scoped(tab, true, () -> build.accept(tab));
    }

    public record Contents(Collection<ItemStack> display, Collection<ItemStack> search) {}

    public static Contents forJei(CreativeModeTab tab, CreativeModeTab.ItemDisplayParameters params) {
        var access = (CreativeTabAccess) tab;
        boolean isolated = inventoryParameters != null && inventoryParameters.needsUpdate(
                params.enabledFeatures(), params.hasPermissions(), params.holders());
        var display = access.auram$display();
        var search = access.auram$search();
        var tree = access.auram$tree();
        if (isolated) access.auram$tree(null);
        try {
            scoped(tab, false, () -> tab.buildContents(params));
            return new Contents(tab.getDisplayItems(), tab.getSearchTabDisplayItems());
        } finally {
            if (isolated) {
                access.auram$display(display);
                access.auram$search(search);
                access.auram$tree(tree);
            }
        }
    }

    private static void scoped(CreativeModeTab tab, boolean inventory, Runnable build) {
        var previous = current;
        boolean wasInventory = forInventory;
        current = tab;
        forInventory = inventory;
        try {
            build.run();
        } finally {
            current = previous;
            forInventory = wasInventory;
        }
    }

    public static void populate(CreativeModeTab tab, CreativeModeTab.DisplayItemsGenerator generator,
            CreativeModeTab.ItemDisplayParameters params, CreativeModeTab.Output output,
            BiConsumer<CreativeModeTab.DisplayItemsGenerator, CreativeModeTab.Output> build) {
        if (Minecraft.getInstance() == null || !Minecraft.getInstance().isSameThread() || tab.getType() != CreativeModeTab.Type.CATEGORY) {
            build.accept(generator, output);
            return;
        }
        if (tab != current) {
            // Explicit mod rebuilds (e.g. FTB loot crates) replace the previous live contribution.
            categories.remove(tab);
            build.accept(generator, output);
            return;
        }
        var variants = categories.computeIfAbsent(tab, ignored -> new Shared[2]);
        int index = params.hasPermissions() ? 1 : 0;
        Shared previous = variants[index];
        variants[index] = null;
        if (previous != null && previous.inventory != forInventory && !previous.params.needsUpdate(
                params.enabledFeatures(), params.hasPermissions(), params.holders())) {
            for (var entry : previous.entries) output.accept(entry.stack.copy(), entry.visibility);
            return;
        }
        long revision = generation;
        List<Entry> entries = new ArrayList<>();
        var base = StaticCreativeCategories.generator(tab, generator, params);
        build.accept(base, (stack, visibility) -> {
            entries.add(new Entry(stack.copy(), visibility));
            output.accept(stack, visibility);
        });
        if (generation == revision) variants[index] = new Shared(params, forInventory, entries);
    }

    @SubscribeEvent
    public static void tags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) invalidate();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        inventoryParameters = null;
        invalidate();
    }

    public static void invalidate() {
        categories.clear();
        inventoryInvalid = true;
        generation++;
    }

    public static boolean consumeInventoryInvalidation() {
        if (!inventoryInvalid || !Minecraft.getInstance().isSameThread()) return false;
        inventoryInvalid = false;
        return true;
    }

    private record Shared(CreativeModeTab.ItemDisplayParameters params, boolean inventory, List<Entry> entries) {}
    private record Entry(ItemStack stack, CreativeModeTab.TabVisibility visibility) {}
}
