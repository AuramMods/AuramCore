package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.entity.FishMountEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishMountEntity.class)
abstract class FishMountMixin {
    @WrapOperation(method = "interact", at = @At(value = "INVOKE", remap = false,
            target = "Lcom/teammetallurgy/aquaculture/entity/FishMountEntity;setDisplayedItem(Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$displayed(FishMountEntity mount, ItemStack fish, Operation<Void> original, Player player, InteractionHand hand) {
        original.call(mount, fish);
        if (!mount.getDisplayedItem().isEmpty()) FishingProgress.work(player, "aquarium/mount", 9, "display", 1, 8);
    }
}
