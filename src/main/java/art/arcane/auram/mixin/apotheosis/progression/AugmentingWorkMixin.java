package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.shadowsoffire.apotheosis.adventure.affix.augmenting.AugmentingMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = AugmentingMenu.class, remap = false)
abstract class AugmentingWorkMixin {
    @WrapMethod(method = "clickMenuButton", remap = true)
    private boolean auram$paidAugment(Player player, int button, Operation<Boolean> original) {
        var menu = (AugmentingMenu) (Object) this;
        int before = menu.getSigils().getCount();
        boolean completed = original.call(player, button);
        if (completed && menu.getSigils().getCount() < before) ApotheologyProgress.augmented(player);
        return completed;
    }
}
