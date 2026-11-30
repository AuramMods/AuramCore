package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyAdaptations;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.apparatus.pyromanticbrazier.PyromanticBrazierBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PyromanticBrazierBlockEntity.class, remap = false)
abstract class BrazierWorkMixin {
    @ModifyExpressionValue(method = "tickServer", at = @At(value = "INVOKE",
            target = "Lcom/klikli_dev/theurgy/content/apparatus/pyromanticbrazier/PyromanticBrazierBlockEntity;getBurnDuration(Lnet/minecraft/world/item/ItemStack;)I"))
    private int auram$increaseValidFuel(int stock, @Share("paidFuel") LocalBooleanRef paidFuel) {
        if (stock <= 0) return stock;
        paidFuel.set(true);
        var owner = TheurgyProgress.operator((PyromanticBrazierBlockEntity) (Object) this);
        return TheurgyAdaptations.increase(stock, TheurgyAdaptations.benefit(owner, TheurgyAdaptations.Perk.EMBERS));
    }

    @Inject(method = "tickServer", at = @At("RETURN"))
    private void auram$recordPaidFuel(CallbackInfo ci, @Share("paidFuel") LocalBooleanRef paidFuel) {
        if (paidFuel.get()) TheurgyProgress.heated((PyromanticBrazierBlockEntity) (Object) this, "brazier");
    }
}
