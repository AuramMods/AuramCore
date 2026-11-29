package art.arcane.auram.compat.mysticism;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.blakebr0.mysticalagriculture.api.farmland.IEssenceFarmland;
import com.blakebr0.mysticalagriculture.block.MysticalCropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

public final class MysticismFields {
    private static final ThreadLocal<ServerPlayer> SCYTHE_PLAYER = new ThreadLocal<>();

    private MysticismFields() {}

    public static BlockPos wateringTarget(Level level, BlockPos hit, ItemStack can) {
        if (level.isClientSide || !MysticismProgress.nativeItem(MysticismProgress.itemId(can))) return null;
        var crop = level.getBlockState(hit);
        if (crop.getBlock() instanceof FarmBlock) return hit.above();
        return hit;
    }

    public static int age(Level level, BlockPos pos) {
        if (pos != null && level.getBlockState(pos).getBlock() instanceof MysticalCropBlock crop) {
            return crop.getAge(level.getBlockState(pos));
        }
        return -1;
    }

    public static void withScythePlayer(Player player, Runnable harvest) {
        var previous = SCYTHE_PLAYER.get();
        if (player instanceof ServerPlayer serverPlayer) SCYTHE_PLAYER.set(serverPlayer);
        try {
            harvest.run();
        } finally {
            if (previous == null) SCYTHE_PLAYER.remove();
            else SCYTHE_PLAYER.set(previous);
        }
    }

    public static double secondSeedRoll(MysticalCropBlock plant, LootParams.Builder loot, double roll) {
        var actor = loot.getOptionalParameter(LootContextParams.THIS_ENTITY);
        var player = actor instanceof ServerPlayer owner ? owner : SCYTHE_PLAYER.get();
        if (!GameplaySkillXp.eligible(player) || player.level() != loot.getLevel()) return roll;
        var origin = loot.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin == null) return roll;
        var soil = loot.getLevel().getBlockState(BlockPos.containing(origin).below()).getBlock();
        if (!(soil instanceof IEssenceFarmland) || plant.getCrop().getSecondaryChance(soil) <= 0) return roll;
        int points = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.SEED);
        return roll - points / 100.0;
    }
}
