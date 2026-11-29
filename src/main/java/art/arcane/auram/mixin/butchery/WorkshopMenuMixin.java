package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.mcreator.butchery.world.inventory.MeatgrinderguiMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class WorkshopMenuMixin {
    @WrapMethod(method = "clicked")
    private void auram$observeWorkstation(int slot, int button, ClickType click, Player actor, Operation<Void> original) {
        var menu = (AbstractContainerMenu) (Object) this;
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) {
            original.call(slot, button, click, actor);
            return;
        }
        int[] outputs = ButcherWorkshop.outputSlots(menu);
        if (outputs == null) {
            original.call(slot, button, click, actor);
            return;
        }
        var before = java.util.Arrays.stream(outputs).mapToObj(index -> menu.getSlot(index).getItem().copy()).toList();
        original.call(slot, button, click, actor);

        if (menu instanceof MeatgrinderguiMenu grinder) ButcherWorkshop.registerGrinder(grinder, player);
        if (click == ClickType.CLONE || click == ClickType.QUICK_CRAFT) return;
        for (int index = 0; index < outputs.length; index++) {
            var taken = before.get(index);
            if (!taken.isEmpty() && menu.getSlot(outputs[index]).getItem().getCount() < taken.getCount()) {
                ButcherWorkshop.productTaken(player, menu, taken);
            }
        }
    }
}
