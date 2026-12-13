package art.arcane.auram.compat.butchery;

import net.mcreator.butchery.init.ButcheryModItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class AdvancementFoods {
    private record Food(ItemStack reference, int bit, ResourceLocation advancement, boolean needsGrinder) {}
    private static final ResourceLocation GRINDER = new ResourceLocation("butchery", "bloodandgears");
    private static final Food[] FOODS = {
            food(ButcheryModItems.RAW_BEEF_MINCE.get(), 1, "groundbreaking", true),
            food(ButcheryModItems.RAW_LAMB_MINCE.get(), 2, "groundbreaking", true),
            food(ButcheryModItems.RAW_SAUSAGE.get(), 4, "the_missing_link", false),
            food(ButcheryModItems.RAW_BLOOD_SAUSAGE.get(), 8, "the_dark_sausage", false),
            food(ButcheryModItems.MEAT_SCRAPS.get(), 16, "a_ruff_meal", true)
    };
    private static final Map<Item, Food> BY_ITEM = new IdentityHashMap<>();
    static {
        for (Food food : FOODS) BY_ITEM.put(food.reference.getItem(), food);
    }

    private AdvancementFoods() {}

    private static Food food(Item item, int bit, String award, boolean needsGrinder) {
        return new Food(new ItemStack(item), bit, new ResourceLocation("butchery", award), needsGrinder);
    }

    public static void tick(ServerPlayer player) {
        var inventory = player.getInventory();
        int mask = scan(inventory.items, 0);
        mask = scan(inventory.armor, mask);
        mask = scan(inventory.offhand, mask);
        if ((mask & 1) == 0) {
            // The Curios tail uses findFirstCurio, which determines which equipped slots are eligible.
            var equipment = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
            if (equipment != null) {
                int[] found = {mask};
                equipment.findFirstCurio(stack -> {
                    Food food = stack.isEmpty() ? null : BY_ITEM.get(stack.getItem());
                    if (food != null && (found[0] & food.bit) == 0 && ItemStack.isSameItemSameTags(food.reference, stack))
                        found[0] |= food.bit;
                    return (found[0] & 1) != 0;
                });
                mask = found[0];
            }
        }
        if (mask == 0) return;
        Food first = FOODS[Integer.numberOfTrailingZeros(mask)];
        var definitions = player.server.getAdvancements();
        var progress = player.getAdvancements();
        if (first.needsGrinder && !progress.getOrStartProgress(definitions.getAdvancement(GRINDER)).isDone()) return;
        var advancement = definitions.getAdvancement(first.advancement);
        var current = progress.getOrStartProgress(advancement);
        if (!current.isDone()) {
            for (String criterion : current.getRemainingCriteria()) progress.award(advancement, criterion);
        }
    }

    private static int scan(List<ItemStack> slots, int mask) {
        for (int i = 0; i < slots.size() && (mask & 1) == 0; i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty()) continue;
            Food food = BY_ITEM.get(stack.getItem());
            if (food != null && (mask & food.bit) == 0 && ItemStack.isSameItemSameTags(stack, food.reference))
                mask |= food.bit;
        }
        return mask;
    }
}
