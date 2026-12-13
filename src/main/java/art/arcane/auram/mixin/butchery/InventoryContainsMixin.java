package art.arcane.auram.mixin.butchery;

import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;

/** The plugin inspects the applied contains(ItemStack) hooks before enabling the combined scan. */
@Mixin(Inventory.class)
abstract class InventoryContainsMixin {}
