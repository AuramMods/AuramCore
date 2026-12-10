package art.arcane.auram.emc.projecte;

import art.arcane.auram.emc.EmcEconomy;
import moze_intel.projecte.api.ItemInfo;
import moze_intel.projecte.api.nbt.INBTProcessor;
import moze_intel.projecte.api.nbt.NBTProcessor;
import moze_intel.projecte.utils.ItemInfoHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Adds each enchantment's table-roll price (see EnchantPricing) to an item's EMC. Replaces ProjectE's processor. */
@NBTProcessor
public final class AuramEnchantmentProcessor implements INBTProcessor {
    @Override
    public String getName() {
        return "AuramEnchantmentProcessor";
    }

    @Override
    public String getDescription() {
        return "Adds the computed price of each enchantment, from the cost of an enchanting-table roll split by result rarity.";
    }

    @Override
    public boolean hasPersistentNBT() {
        return true;
    }

    @Override
    public long recalculateEMC(@NotNull ItemInfo info, long currentEMC) throws ArithmeticException {
        Map<Enchantment, Integer> enchants = ItemInfoHelper.getEnchantments(info);
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            if (id == null) continue;
            long units = EmcEconomy.enchantmentUnits(id.toString(), entry.getValue());
            if (units > 0) currentEMC = Math.addExact(currentEMC, units);
        }
        return currentEMC;
    }

    @Override
    public @Nullable CompoundTag getPersistentNBT(@NotNull ItemInfo info) {
        CompoundTag tag = info.getNBT();
        if (tag == null) return null;
        String location = ItemInfoHelper.getEnchantTagLocation(info);
        if (!tag.contains(location, Tag.TAG_LIST)) return null;
        CompoundTag out = new CompoundTag();
        ListTag enchantments = tag.getList(location, Tag.TAG_COMPOUND);
        out.put(location, enchantments);
        return out;
    }
}
