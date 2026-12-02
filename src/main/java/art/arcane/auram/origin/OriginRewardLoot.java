package art.arcane.auram.origin;

import dev.ftb.mods.ftbquests.quest.reward.ItemReward;
import dev.ftb.mods.ftbquests.quest.loot.RewardTable;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.List;

final class OriginRewardLoot {
    private OriginRewardLoot() {}

    static void rollTable(List<ItemStack> loot, RandomSource random, RewardTable table) {
        if (table == null) return;
        // Copy item rewards without claiming them or touching quest progress.
        for (var weighted : table.generateWeightedRandomRewards(random, 1, true)) {
            if (weighted.getReward() instanceof ItemReward reward) addItem(loot, reward);
        }
    }

    static void addItem(List<ItemStack> loot, ItemReward reward) {
        var stack = reward.getItem();
        if (stack.isEmpty()) return;
        int limit = stack.getMaxStackSize();
        for (int remaining = reward.getCount(); remaining > 0; remaining -= limit) {
            loot.add(stack.copyWithCount(Math.min(limit, remaining)));
        }
    }
}
