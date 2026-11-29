package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.item.ItemMessageInABottle;
import com.teammetallurgy.aquaculture.item.LootBoxItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

final class SalvageMixin {
    @Mixin(LootBoxItem.class)
    abstract static class Cache {
        @ModifyReturnValue(method = "use", at = @At("RETURN"))
        private InteractionResultHolder<ItemStack> auram$opened(InteractionResultHolder<ItemStack> result,
                                                                  Level level, Player player, InteractionHand hand) {
            if (result.getResult().consumesAction()) FishingProgress.work(player, "salvage/box", 11, "salvage", 2, 12);
            return result;
        }
    }

    @Mixin(ItemMessageInABottle.class)
    abstract static class Bottle {
        @WrapOperation(method = "use", at = @At(value = "INVOKE",
                target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
        private void auram$read(ItemStack message, int count, Operation<Void> original,
                                Level level, Player player, InteractionHand hand) {
            int before = message.getCount();
            original.call(message, count);
            if (message.getCount() < before) FishingProgress.work(player, "salvage/bottle", 8, "salvage", 1, 12);
        }
    }
}
