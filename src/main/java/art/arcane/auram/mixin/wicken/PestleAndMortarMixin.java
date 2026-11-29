package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.joefoxe.hexerei.tileentity.PestleAndMortarTile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PestleAndMortarTile.class, remap = false)
abstract class PestleAndMortarMixin {
    @WrapOperation(method = "interactPestleAndMortar", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/tileentity/PestleAndMortarTile;putItems(ILnet/minecraft/world/item/ItemStack;)I"))
    private int wicken$load(PestleAndMortarTile station, int slot, ItemStack held, Operation<Integer> original, Player player) {
        int result = original.call(station, slot, held);
        if (result > 0) WickenWorkstation.record(station, "batch", player, 0, 5);
        return result;
    }

    @ModifyExpressionValue(method = "lambda$craft$2", at = @At(value = "INVOKE",
            target = "Lnet/joefoxe/hexerei/data/recipes/PestleAndMortarRecipe;getGrindingTime()I"))
    private int wicken$grindingTime(int ticks) {
        var operator = WickenWorkstation.operator((PestleAndMortarTile) (Object) this, "batch", 0, 5);
        return WickenAdaptations.shorter(ticks, WickenAdaptations.benefit(operator, WickenAdaptations.Perk.GRIND));
    }

    @WrapMethod(method = "craftTheItem")
    private void wicken$finishedGrinding(ItemStack target, Operation<Void> original) {
        var station = (PestleAndMortarTile) (Object) this;
        var operator = WickenWorkstation.operator(station, "batch", 0, 5);
        original.call(target);
        WickenWorkstation.clear(station, "batch");
        if (!station.getItem(5).isEmpty()) {
            WickenProgress.work(operator, "mortar/grind", 12, "grinding", 1, 18);
            WickenProgress.product(operator, "grind", station.getItem(5), 7);
        }
    }

    @Inject(method = "setItem", remap = true, at = @At("HEAD"))
    private void wicken$invalidateReplacedInput(int slot, ItemStack input, CallbackInfo ci) {
        var station = (PestleAndMortarTile) (Object) this;
        if (slot >= 0 && slot < 5 && !ItemStack.matches(station.getItem(slot), input)) {
            WickenWorkstation.clear(station, "batch");
        }
    }

    @Inject(method = "removeItem", remap = true, at = @At("RETURN"))
    private void wicken$invalidateExtractedInput(int slot, int count, CallbackInfoReturnable<ItemStack> ci) {
        if (slot >= 0 && slot < 5 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((PestleAndMortarTile) (Object) this, "batch");
        }
    }

    @Inject(method = "interactPestleAndMortar", at = @At("RETURN"))
    private void wicken$forgetEmptyInputs(Player player, BlockHitResult hit, CallbackInfoReturnable<Integer> ci) {
        var station = (PestleAndMortarTile) (Object) this;
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
        for (int slot = 0; slot < 5; slot++) {
            if (!station.getItem(slot).isEmpty()) return;
        }
        WickenWorkstation.clear(station, "batch");
    }
}
