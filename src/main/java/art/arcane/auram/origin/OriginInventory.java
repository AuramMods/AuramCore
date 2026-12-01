package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.ToolAction;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.fml.ModList;

import java.util.List;

final class OriginInventory {
    private static final TagKey<Item> STARTER_TOOLS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Auram.MODID, "starter_tools"));
    private static final List<ToolAction> TOOL_ACTIONS = List.of(ToolActions.AXE_DIG, ToolActions.PICKAXE_DIG,
            ToolActions.SHOVEL_DIG, ToolActions.HOE_DIG, ToolActions.SWORD_DIG, ToolActions.SHEARS_DIG,
            ToolActions.FISHING_ROD_CAST, ToolActions.SHIELD_BLOCK);

    private OriginInventory() {}

    static void give(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        var remaining = stack.copy();
        var inventory = player.getInventory();
        var slot = LivingEntity.getEquipmentSlotForItem(remaining);
        int hotbarSize = Inventory.getSelectionSize();
        if (slot.getType() == EquipmentSlot.Type.ARMOR) {
            if (player.getItemBySlot(slot).isEmpty()) player.setItemSlot(slot, remaining.split(1));
        } else if (hotbarItem(remaining)) {
            insert(inventory, remaining, 0, hotbarSize);
        } else if (ModList.get().isLoaded("curios")) {
            remaining = OriginCurios.equip(player, remaining);
        }
        insert(inventory, remaining, hotbarSize, inventory.items.size());
        if (!remaining.isEmpty()) player.drop(remaining, false);
    }

    private static boolean hotbarItem(ItemStack stack) {
        var item = stack.getItem();
        return stack.isEdible() || stack.is(Tags.Items.TOOLS) || stack.is(STARTER_TOOLS)
                || item instanceof TieredItem || item instanceof ProjectileWeaponItem || item instanceof FlintAndSteelItem
                || TOOL_ACTIONS.stream().anyMatch(stack::canPerformAction);
    }

    private static void insert(Inventory inventory, ItemStack stack, int first, int end) {
        for (int index = first; index < end && !stack.isEmpty(); index++) {
            var existing = inventory.getItem(index);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, stack)) {
                int room = Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
                if (room > 0) existing.grow(stack.split(room).getCount());
            }
        }
        for (int index = first; index < end && !stack.isEmpty(); index++) {
            if (inventory.getItem(index).isEmpty()) {
                inventory.setItem(index, stack.split(Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize())));
            }
        }
    }
}
