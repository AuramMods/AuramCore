package art.arcane.auram.origin;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

public record OriginDefinition(ResourceLocation id, String nameKey, ResourceLocation icon, int color,
                               List<ItemStack> items, Map<EquipmentSlot, ItemStack> equipment, List<ItemStack> books,
                               double startingMaxHealth, CompoundTag extraData, boolean inheritsGlobalStarterItems) {
    public OriginDefinition(ResourceLocation id, String nameKey, ResourceLocation icon, int color,
                            List<ItemStack> items, Map<EquipmentSlot, ItemStack> equipment, List<ItemStack> books,
                            double startingMaxHealth, CompoundTag extraData) {
        this(id, nameKey, icon, color, items, equipment, books, startingMaxHealth, extraData, true);
    }

    public OriginDefinition {
        Objects.requireNonNull(id);
        Objects.requireNonNull(nameKey);
        Objects.requireNonNull(icon);
        if (!Double.isFinite(startingMaxHealth) || startingMaxHealth <= 0 || startingMaxHealth > 1024) {
            throw new IllegalArgumentException("Starting max health must be above zero and at most 1024");
        }
        items = copyStacks(items);
        equipment = copyEquipment(equipment);
        books = copyStacks(books);
        extraData = extraData.copy();
    }

    @Override public List<ItemStack> items() { return copyStacks(items); }
    @Override public Map<EquipmentSlot, ItemStack> equipment() { return copyEquipment(equipment); }
    @Override public List<ItemStack> books() { return copyStacks(books); }
    @Override public CompoundTag extraData() { return extraData.copy(); }

    static List<ItemStack> copyStacks(List<ItemStack> stacks) {
        return stacks.stream().map(ItemStack::copy).toList();
    }

    private static Map<EquipmentSlot, ItemStack> copyEquipment(Map<EquipmentSlot, ItemStack> equipment) {
        return equipment.entrySet().stream().collect(Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> entry.getValue().copy()));
    }
}
