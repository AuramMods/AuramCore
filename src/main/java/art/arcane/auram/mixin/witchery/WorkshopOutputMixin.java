package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.DistilleryBlockEntity;
import art.arcane.witchery.block.entity.WitchesOvenBlockEntity;
import art.arcane.witchery.crafting.SpinningRecipe;
import art.arcane.witchery.menu.DistilleryMenu;
import art.arcane.witchery.menu.SpinningWheelMenu;
import art.arcane.witchery.menu.WitchesOvenMenu;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AbstractContainerMenu.class)
abstract class WorkshopOutputMixin {
    @WrapMethod(method = "clicked")
    private void auram$collectWitcheryOutput(int slot, int button, ClickType click, Player actor, Operation<Void> original) {
        if (actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player)
                && (click == ClickType.PICKUP || click == ClickType.QUICK_MOVE || click == ClickType.SWAP)) {
            var menu = (AbstractContainerMenu) (Object) this;
            String station = auram$witcheryStation(menu, slot);
            if (station != null) {
                var outputSlot = menu.getSlot(slot);
                ItemStack stack = outputSlot.getItem();
                int count = stack.getCount();
                ItemStack output = stack.copyWithCount(1);
                original.call(slot, button, click, actor);
                if (count > 0 && outputSlot.getItem().getCount() < count) {
                    WitcheryProgress.collected(player, station, output);
                }
                return;
            }
        }
        original.call(slot, button, click, actor);
    }

    @Unique
    private static String auram$witcheryStation(AbstractContainerMenu menu, int slot) {
        if (menu instanceof WitchesOvenMenu && (slot == WitchesOvenBlockEntity.RESULT_SLOT
                || slot == WitchesOvenBlockEntity.FUME_SLOT)) return "oven";
        if (menu instanceof DistilleryMenu && slot >= DistilleryBlockEntity.FIRST_RESULT
                && slot < DistilleryBlockEntity.SLOT_COUNT) return "distillery";
        if (menu instanceof SpinningWheelMenu && slot == SpinningRecipe.OUTPUT_SLOT) return "wheel";
        return null;
    }
}
