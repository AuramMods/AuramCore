package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.shadowsoffire.apotheosis.adventure.Adventure;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.cutting.GemCuttingMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GemCuttingMenu.class, remap = false)
abstract class GemCutWorkMixin {
    @WrapMethod(method = "clickMenuButton", remap = true)
    private boolean auram$paidCut(Player user, int button, Operation<Boolean> original) {
        if (!(user instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return original.call(user, button);
        var menu = (GemCuttingMenu) (Object) this;
        var dust = menu.getSlot(1);
        int initial = dust.getItem().getCount();
        boolean result = original.call(user, button);
        if (button == 0 && result) {
            ApotheologyProgress.cut(player, menu.getSlot(0).getItem());
            int rebate = ApotheologyAdaptations.dustRebate(player, initial - dust.getItem().getCount());
            if (rebate > 0) player.getInventory().placeItemBackInInventory(new ItemStack(Adventure.Items.GEM_DUST.get(), rebate));
        }
        return result;
    }
}
