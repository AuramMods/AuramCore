package art.arcane.auram.compat.malum;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

/** Ties credit to the actual primary stack inserted by a player during this load. */
public final class MalumWorkInput {
    private UUID supplier;
    private ItemStack inserted = ItemStack.EMPTY;
    private int count;

    public void update(Player player, ItemStack before, int beforeCount, ItemStack after) {
        if (after.isEmpty() || after != before || after.getCount() != beforeCount) {
            clear();
            if (!after.isEmpty() && (after != before || after.getCount() > beforeCount)
                    && player instanceof ServerPlayer serverPlayer && GameplaySkillXp.eligible(serverPlayer)) {
                supplier = player.getUUID();
                inserted = after;
                count = after.getCount();
            }
        }
    }

    public ServerPlayer owner(Level level, ItemStack actual) {
        if (supplier == null || !(level instanceof ServerLevel serverLevel)) return null;
        if (inserted != actual || actual.isEmpty() || actual.getCount() > count) {
            clear();
            return null;
        }
        count = actual.getCount();
        return serverLevel.getEntity(supplier) instanceof ServerPlayer player ? player : null;
    }

    private void clear() {
        supplier = null;
        inserted = ItemStack.EMPTY;
        count = 0;
    }
}
