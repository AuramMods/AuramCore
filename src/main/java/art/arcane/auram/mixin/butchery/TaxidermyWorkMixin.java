package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.mcreator.butchery.network.TaxidermystationguiSlotMessage;
import net.mcreator.butchery.world.inventory.TaxidermystationguiMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = TaxidermystationguiSlotMessage.class, remap = false)
abstract class TaxidermyWorkMixin {
    @WrapMethod(method = "handleSlotAction")
    private static void auram$paidMount(Player actor, int slot, int change, int count, int x, int y, int z,
                                       Operation<Void> original) {
        if (!(actor instanceof ServerPlayer player) || slot != 3 || change != 1
                || !(player.containerMenu instanceof TaxidermystationguiMenu menu)
                || menu.world != player.level() || menu.x != x || menu.y != y || menu.z != z
                || !menu.stillValid(player)) {
            original.call(actor, slot, change, count, x, y, z);
            return;
        }
        var level = player.serverLevel();
        var pos = new BlockPos(x, y, z);
        int first = ButcherWorkshop.count(level, pos, 0);
        int second = ButcherWorkshop.count(level, pos, 1);
        int third = ButcherWorkshop.count(level, pos, 2);
        original.call(actor, slot, change, count, x, y, z);
        if (first > ButcherWorkshop.count(level, pos, 0)
                && second > ButcherWorkshop.count(level, pos, 1)
                && third > ButcherWorkshop.count(level, pos, 2)) {
            ButcherProgress.work(player, "taxidermy/mount", 20, 2, 26);
        }
    }
}
