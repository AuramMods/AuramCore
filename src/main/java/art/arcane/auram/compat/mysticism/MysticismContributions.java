package art.arcane.auram.compat.mysticism;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;
import java.util.WeakHashMap;

public final class MysticismContributions {
    private static final WeakHashMap<BlockEntity, Input> INPUTS = new WeakHashMap<>();

    private MysticismContributions() {}

    public static void supply(BlockEntity station, ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty() && GameplaySkillXp.eligible(player)) {
            INPUTS.put(station, new Input(player.getUUID(), stack, stack.copy()));
        } else {
            clear(station);
        }
    }

    public static void clear(BlockEntity station) {
        INPUTS.remove(station);
    }

    public static void keepConsumedBatch(BlockEntity station, ItemStack before, ItemStack remaining) {
        var input = INPUTS.get(station);
        if (input == null) return;
        if (input.stack == before && !remaining.isEmpty() && remaining.getCount() < input.original.getCount()
                && ItemStack.isSameItemSameTags(remaining, input.original)) {
            INPUTS.put(station, new Input(input.owner, remaining, remaining.copy()));
        } else {
            clear(station);
        }
    }

    public static ServerPlayer operator(BlockEntity station, ItemStack current) {
        var input = INPUTS.get(station);
        if (input == null) return null;
        if (current.isEmpty() || input.stack != current || current.getCount() > input.original.getCount()
                || !ItemStack.isSameItemSameTags(current, input.original)) {
            clear(station);
            return null;
        }

        var level = station.getLevel();
        if (level == null || level.getServer() == null || station.isRemoved()) return null;
        var player = level.getServer().getPlayerList().getPlayer(input.owner);
        return GameplaySkillXp.eligible(player) && player.level() == level
                && player.distanceToSqr(station.getBlockPos().getCenter()) <= 256.0 ? player : null;
    }

    private record Input(UUID owner, ItemStack stack, ItemStack original) {}
}
