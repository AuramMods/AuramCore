package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenBrushWear;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class BrushDurabilityMixin {
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void wicken$preserveBrush(int amount, RandomSource random, ServerPlayer source,
                                      CallbackInfoReturnable<Boolean> ci) {
        if (amount == 1 && source == null && WickenBrushWear.preserves((ItemStack) (Object) this)) {
            ci.setReturnValue(false);
        }
    }
}
