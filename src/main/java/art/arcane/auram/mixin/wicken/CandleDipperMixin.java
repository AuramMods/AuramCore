package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.joefoxe.hexerei.tileentity.CandleDipperTile;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CandleDipperTile.class, remap = false)
abstract class CandleDipperMixin {
    @WrapOperation(method = "interactDipper", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/tileentity/CandleDipperTile;putItems(ILnet/minecraft/world/item/ItemStack;)I"))
    private int wicken$load(CandleDipperTile station, int slot, ItemStack held, Operation<Integer> original, Player player) {
        int count = held.getCount();
        int result = original.call(station, slot, held);
        if (held.getCount() < count) WickenWorkstation.record(station, "dip" + slot, player, slot, 1);
        return result;
    }

    @ModifyExpressionValue(method = "lambda$craft$2", at = {
            @At(value = "INVOKE", target = "Lnet/joefoxe/hexerei/data/recipes/DipperRecipe;getDryingTime()I"),
            @At(value = "INVOKE", target = "Lnet/joefoxe/hexerei/data/recipes/DipperRecipe;getDippingTime()I")
    })
    private int wicken$duration(int ticks, @Local CandleDipperTile.DipperSlot slot) {
        var operator = wicken$operator(slot.index);
        return WickenAdaptations.shorter(ticks, WickenAdaptations.benefit(operator, WickenAdaptations.Perk.DIP));
    }

    @WrapOperation(method = "craft", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"))
    private Object wicken$finishedDipping(NonNullList<ItemStack> items, int slot, Object output, Operation<Object> original) {
        var station = (CandleDipperTile) (Object) this;
        var operator = wicken$operator(slot);
        Object prior = original.call(items, slot, output);
        WickenWorkstation.clear(station, "dip" + slot);
        if (operator != null && output instanceof ItemStack result && !result.isEmpty()) {
            WickenProgress.work(operator, "dipper/finish", 13, "dipping", 1, 18);
            WickenProgress.product(operator, "dip", result, 6);
            if (result.getTag() != null && result.getTag().contains("effect")) {
                WickenProgress.work(operator, "candle/" + result.getTag().getString("effect"), 8, "effects", 0, 0);
            }
        }
        return prior;
    }

    @Unique
    private net.minecraft.server.level.ServerPlayer wicken$operator(int index) {
        return WickenWorkstation.operator((CandleDipperTile) (Object) this, "dip" + index, index, 1);
    }

    @Inject(method = "setItem", remap = true, at = @At("HEAD"))
    private void wicken$invalidateReplacedInput(int slot, ItemStack input, CallbackInfo ci) {
        var station = (CandleDipperTile) (Object) this;
        if (slot >= 0 && slot < 3 && !ItemStack.matches(station.getItem(slot), input)) {
            WickenWorkstation.clear(station, "dip" + slot);
        }
    }

    @Inject(method = "removeItem", remap = true, at = @At("RETURN"))
    private void wicken$invalidateExtractedInput(int slot, int count, CallbackInfoReturnable<ItemStack> ci) {
        if (slot >= 0 && slot < 3 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((CandleDipperTile) (Object) this, "dip" + slot);
        }
    }

    @Inject(method = "interactDipper", at = @At("RETURN"))
    private void wicken$forgetEmptyInputs(Player player, BlockHitResult hit, CallbackInfoReturnable<Integer> ci) {
        var station = (CandleDipperTile) (Object) this;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
        for (int slot = 0; slot < 3; slot++) {
            if (station.getItem(slot).isEmpty()) WickenWorkstation.clear(station, "dip" + slot);
        }
    }
}
