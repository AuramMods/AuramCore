package art.arcane.auram.mixin.embers;

import art.arcane.auram.compat.embers.EmbersProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.rekindled.embers.blockentity.InfernoForgeBottomBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InfernoForgeBottomBlockEntity.class, remap = false)
public class InfernoTemperingMixin {
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/rekindled/embers/api/augment/AugmentUtil;setLevel(Lnet/minecraft/world/item/ItemStack;I)V"))
    private static void auram$temperedEquipment(ItemStack gear, int level, Operation<Void> original, @Local ItemEntity dropped) {
        original.call(gear, level);
        if (dropped.getOwner() instanceof ServerPlayer player) EmbersProgress.tempered(player);
    }
}
