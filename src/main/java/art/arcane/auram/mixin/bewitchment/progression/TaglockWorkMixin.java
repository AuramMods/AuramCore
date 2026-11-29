package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.item.TaglockItem", remap = false)
abstract class TaglockWorkMixin {
    @WrapOperation(method = "useTaglock", at = @At(value = "INVOKE",
            target = "Lmoriyashiine/bewitchment/common/misc/BWUtil;addItemToInventoryAndConsume(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/ItemStack;)V"))
    private static void auram$filled(Player player, InteractionHand hand, ItemStack output, Operation<Void> give) {
        var tag = output.getTag();
        give.call(player, hand, output);
        if (tag != null && tag.hasUUID("OwnerUUID")) {
            WickedProgress.work(player, "signs/taglock", 10, 1, 24);
        }
    }
}
