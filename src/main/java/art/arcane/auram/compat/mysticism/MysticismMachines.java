package art.arcane.auram.compat.mysticism;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.blakebr0.cucumber.container.BaseContainerMenu;
import com.blakebr0.cucumber.tileentity.BaseInventoryTileEntity;
import com.blakebr0.mysticalagriculture.api.util.AugmentUtils;
import com.blakebr0.mysticalagriculture.api.util.MobSoulUtils;
import com.blakebr0.mysticalagriculture.container.EnchanterContainer;
import com.blakebr0.mysticalagriculture.container.HarvesterContainer;
import com.blakebr0.mysticalagriculture.container.ReprocessorContainer;
import com.blakebr0.mysticalagriculture.container.SoulExtractorContainer;
import com.blakebr0.mysticalagriculture.container.SouliumSpawnerContainer;
import com.blakebr0.mysticalagriculture.container.TinkeringTableContainer;
import com.blakebr0.mysticalagriculture.init.ModEnchantments;
import com.blakebr0.mysticalagriculture.item.SoulJarItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.WeakHashMap;

public final class MysticismMachines {
    private static final WeakHashMap<BaseInventoryTileEntity, ItemStack> SOUL_OUTPUTS = new WeakHashMap<>();
    private MysticismMachines() {}

    public record Action(BaseInventoryTileEntity tile, Station station, ItemStack[] before, ItemStack enchantment, boolean paidSoulOutput) {}

    public static Action beforeClick(AbstractContainerMenu menu, ServerPlayer player) {
        if (!(menu instanceof BaseContainerMenu nativeMenu) || menu != player.containerMenu
                || !GameplaySkillXp.eligible(player) || !nativeMenu.stillValid(player)) return null;

        Station station = Station.forMenu(menu);
        if (station == null) return null;
        var world = player.serverLevel();
        var pos = nativeMenu.getBlockPos();
        if (!world.hasChunkAt(pos) || !(world.getBlockEntity(pos) instanceof BaseInventoryTileEntity tile)
                || !tile.getBlockState().is(station.block())) return null;

        var inventory = tile.getInventory();
        ItemStack[] before = new ItemStack[inventory.getSlots()];
        for (int slot = 0; slot < before.length; slot++) before[slot] = inventory.getStackInSlot(slot).copy();
        ItemStack enchantment = station == Station.ENCHANTER ? menu.getSlot(3).getItem().copy() : ItemStack.EMPTY;
        boolean paidSoulOutput = station == Station.EXTRACTOR && isPaidJar(tile);
        return new Action(tile, station, before, enchantment, paidSoulOutput);
    }

    public static void afterClick(ServerPlayer player, Action action, int clickedSlot, ClickType type) {
        if (action == null) return;
        var tile = action.tile;
        var station = action.station;
        var inventory = tile.getInventory();

        if (station == Station.REPROCESSOR || station == Station.SPAWNER) {
            var before = action.before[0];
            var current = inventory.getStackInSlot(0);
            boolean sameStack = ItemStack.isSameItemSameTags(before, current);
            if (!current.isEmpty() && (!sameStack || current.getCount() > before.getCount())) {
                MysticismContributions.supply(tile, player, current);
            } else if (!sameStack || current.getCount() < before.getCount()) {
                MysticismContributions.clear(tile);
            }
        }
        if (station == Station.EXTRACTOR && !isPaidJar(tile)) {
            SOUL_OUTPUTS.remove(tile);
        }
        if (type == ClickType.THROW || type == ClickType.CLONE) return;

        if (station == Station.ENCHANTER) {
            if (clickedSlot != 3 || action.enchantment.isEmpty()) return;
            for (int slot = 0; slot < action.before.length; slot++) {
                if (decreased(action.before[slot], inventory.getStackInSlot(slot))) {
                    MysticismProgress.work(player, "machine/enchanted", 17, "enchanting", 2, 32);
                    if (EnchantmentHelper.getEnchantments(action.enchantment).containsKey(ModEnchantments.MYSTICAL_ENLIGHTENMENT.get())) {
                        MysticismProgress.work(player, "machine/enlightenment", 13, "enchanting", 0, 0);
                    }
                    return;
                }
            }
        } else if (station == Station.TINKERING) {
            var before = action.before[0];
            var after = inventory.getStackInSlot(0);
            if (!before.isEmpty() && after.is(before.getItem())) {
                var previous = AugmentUtils.getAugments(before);
                for (var augment : AugmentUtils.getAugments(after)) {
                    if (!previous.contains(augment)) {
                        MysticismProgress.work(player, "tinkering/augmented", 17, "tinkering", 2, 24);
                        return;
                    }
                }
            }
        } else {
            if (station == Station.EXTRACTOR && !action.paidSoulOutput()) return;
            for (int slot = station.firstOutput; slot >= 0 && slot < action.before.length; slot++) {
                var product = action.before[slot];
                if (!decreased(product, inventory.getStackInSlot(slot))) continue;
                MysticismProgress.work(player, station.evidence, 16, "machine_collection", 2, 38);
                if (station == Station.EXTRACTOR && product.getItem() instanceof SoulJarItem && MobSoulUtils.isJarFull(product)) {
                    MysticismProgress.work(player, "soul/full", 17, "souls", 0, 0);
                }
                break;
            }
        }
    }

    public static void noteExtracted(BaseInventoryTileEntity tile, ItemStack jar) {
        SOUL_OUTPUTS.put(tile, jar);
    }

    public static boolean isPaidJar(BaseInventoryTileEntity tile) {
        return SOUL_OUTPUTS.get(tile) == tile.getInventory().getStackInSlot(2);
    }

    private static boolean decreased(ItemStack before, ItemStack after) {
        return !before.isEmpty() && (after.getCount() < before.getCount() || !ItemStack.isSameItemSameTags(before, after));
    }

    public enum Station {
        REPROCESSOR("seed_reprocessor", 2, "machine/reprocessed"),
        HARVESTER("harvester", 1, "machine/harvested"),
        EXTRACTOR("soul_extractor", 2, "machine/extracted"),
        SPAWNER("soulium_spawner", -1, ""),
        ENCHANTER("enchanter", -1, ""),
        TINKERING("tinkering_table", -1, "");

        private final String path;
        private final int firstOutput;
        private final String evidence;

        Station(String path, int firstOutput, String evidence) {
            this.path = path;
            this.firstOutput = firstOutput;
            this.evidence = evidence;
        }

        static Station forMenu(AbstractContainerMenu menu) {
            if (menu instanceof ReprocessorContainer) return REPROCESSOR;
            if (menu instanceof HarvesterContainer) return HARVESTER;
            if (menu instanceof SoulExtractorContainer) return EXTRACTOR;
            if (menu instanceof SouliumSpawnerContainer) return SPAWNER;
            if (menu instanceof EnchanterContainer) return ENCHANTER;
            if (menu instanceof TinkeringTableContainer) return TINKERING;
            return null;
        }

        net.minecraft.world.level.block.Block block() {
            return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(MysticismProgress.itemId(path));
        }
    }
}
