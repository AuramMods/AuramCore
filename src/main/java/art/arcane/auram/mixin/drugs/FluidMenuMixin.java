package art.arcane.auram.mixin.drugs;

import art.arcane.auram.compat.drugs.DrugsProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import ivorius.psychedelicraft.screen.FluidMachineMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(AbstractContainerMenu.class)
abstract class FluidMenuMixin {
    @WrapMethod(method = "clicked")
    private void auram$inputOwner(int slot, int button, ClickType type, Player actor, Operation<Void> original) {
        Runnable compare = actor instanceof ServerPlayer player && (Object) this instanceof FluidMachineMenu menu
                ? DrugsProgress.observeMenu(menu, player, menu.getPosition()) : null;
        original.call(slot, button, type, actor);
        if (compare != null) compare.run();
    }
}
