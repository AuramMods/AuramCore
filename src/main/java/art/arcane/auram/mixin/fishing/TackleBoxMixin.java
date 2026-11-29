package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.teammetallurgy.aquaculture.inventory.container.TackleBoxContainer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(TackleBoxContainer.class)
abstract class TackleBoxMixin {
    @Shadow(remap = false) public Slot slotHook;
    @Shadow(remap = false) public Slot slotLine;
    @Shadow(remap = false) public Slot slotBobber;

    @WrapMethod(method = "clicked")
    private void auram$changedRig(int slot, int button, ClickType type, Player player, Operation<Void> original) {
        if (!(player instanceof ServerPlayer) || slotHook == null || slotLine == null || slotBobber == null) {
            original.call(slot, button, type, player);
            return;
        }
        boolean fitted = slotHook.hasItem();
        boolean colored = FishingProgress.dyed(slotLine.getItem()) || FishingProgress.dyed(slotBobber.getItem());
        original.call(slot, button, type, player);
        if (!fitted && slotHook.hasItem()) FishingProgress.work(player, "tackle/fitted", 8, "tackle", 0, 0);
        if (!colored && (FishingProgress.dyed(slotLine.getItem()) || FishingProgress.dyed(slotBobber.getItem())))
            FishingProgress.work(player, "tackle/colored", 6, "tackle", 0, 0);
    }
}
