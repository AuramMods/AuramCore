package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedAdaptations;
import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "moriyashiine.bewitchment.common.item.ContractItem", remap = false)
abstract class ContractWorkMixin {
    @ModifyExpressionValue(method = "m_5922_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/nbt/CompoundTag;m_128451_(Ljava/lang/String;)I"))
    private int auram$longerContract(int duration, @Local(argsOnly = true) LivingEntity user) {
        return WickedAdaptations.addedDuration(user, WickedAdaptations.Perk.PACT, duration);
    }

    @Inject(method = "m_5922_", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/world/item/ItemStack;m_41774_(I)V"))
    private void auram$contractSigned(ItemStack stack, Level level, LivingEntity user,
                                     CallbackInfoReturnable<ItemStack> result) {
        WickedProgress.work(user, "demon/contract", 19, 2, 28);
    }
}
