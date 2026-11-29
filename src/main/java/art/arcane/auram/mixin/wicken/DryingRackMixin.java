package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.joefoxe.hexerei.tileentity.DryingRackTile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DryingRackTile.class, remap = false)
abstract class DryingRackMixin {
    @WrapOperation(method = "interactDryingRack", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/tileentity/DryingRackTile;putItems(ILnet/minecraft/world/item/ItemStack;)I"))
    private int wicken$hang(DryingRackTile station, int slot, ItemStack held, Operation<Integer> original, Player player) {
        int count = held.getCount();
        int result = original.call(station, slot, held);
        if (held.getCount() < count) WickenWorkstation.record(station, "rack" + slot, player, slot, 1);
        return result;
    }

    @ModifyExpressionValue(method = "lambda$craft$1", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/data/recipes/DryingRackRecipe;getDryingTime()I"))
    private int wicken$dryingTime(int ticks, @Local(argsOnly = true) int slot) {
        var station = (DryingRackTile) (Object) this;
        var operator = WickenWorkstation.operator(station, "rack" + slot, slot, 1);
        return WickenAdaptations.shorter(ticks, WickenAdaptations.benefit(operator, WickenAdaptations.Perk.AIR));
    }

    @WrapMethod(method = "craftTheItem")
    private void wicken$finishedDrying(ItemStack target, int slot, Operation<Void> original) {
        var station = (DryingRackTile) (Object) this;
        var operator = WickenWorkstation.operator(station, "rack" + slot, slot, 1);
        original.call(target, slot);
        WickenWorkstation.clear(station, "rack" + slot);
        if (!station.getItem(slot).isEmpty()) {
            WickenProgress.work(operator, "rack/dry", 11, "drying", 1, 18);
            WickenProgress.product(operator, "dry", station.getItem(slot), 6);
        }
    }

    @Inject(method = "setItem", remap = true, at = @At("HEAD"))
    private void wicken$invalidateReplacedInput(int slot, ItemStack input, CallbackInfo ci) {
        var station = (DryingRackTile) (Object) this;
        if (slot >= 0 && slot < 3 && !ItemStack.matches(station.getItem(slot), input)) {
            WickenWorkstation.clear(station, "rack" + slot);
        }
    }

    @Inject(method = "removeItem", remap = true, at = @At("RETURN"))
    private void wicken$invalidateExtractedInput(int slot, int count, CallbackInfoReturnable<ItemStack> ci) {
        if (slot >= 0 && slot < 3 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((DryingRackTile) (Object) this, "rack" + slot);
        }
    }

    @Inject(method = "interactDryingRack", at = @At("RETURN"))
    private void wicken$forgetEmptyInputs(Player player, BlockHitResult hit, CallbackInfoReturnable<Integer> ci) {
        var station = (DryingRackTile) (Object) this;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
        for (int slot = 0; slot < 3; slot++) {
            if (station.getItem(slot).isEmpty()) WickenWorkstation.clear(station, "rack" + slot);
        }
    }
}
