package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismMachines;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class MachineMenuMixin {
    @WrapMethod(method = "clicked")
    private void auram$recordMysticalWork(int slot, int button, ClickType type, Player actor, Operation<Void> original) {
        if (actor instanceof ServerPlayer player) {
            var action = MysticismMachines.beforeClick((AbstractContainerMenu) (Object) this, player);
            original.call(slot, button, type, actor);
            MysticismMachines.afterClick(player, action, slot, type);
        } else {
            original.call(slot, button, type, actor);
        }
    }
}
