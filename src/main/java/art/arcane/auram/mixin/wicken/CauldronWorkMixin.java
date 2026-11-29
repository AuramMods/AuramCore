package art.arcane.auram.mixin.wicken;

import art.arcane.auram.compat.wicken.WickenAdaptations;
import art.arcane.auram.compat.wicken.WickenProgress;
import art.arcane.auram.compat.wicken.WickenWorkstation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.joefoxe.hexerei.tileentity.MixingCauldronTile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MixingCauldronTile.class, remap = false)
abstract class CauldronWorkMixin {
    @Unique private int wicken$stirRate;
    @Unique private int wicken$stirRemainder;

    @Inject(method = "captureItem", at = @At("RETURN"))
    private void wicken$captureIngredient(ItemEntity item, CallbackInfoReturnable<Boolean> ci) {
        MixingCauldronTile station = (MixingCauldronTile) (Object) this;
        if (ci.getReturnValue() && station.getLevel() instanceof ServerLevel
                && item.getOwner() instanceof Player player) {
            WickenWorkstation.record(station, "batch", player, 0, 8);
        }
    }

    @Inject(method = "setItem", remap = true, at = @At("HEAD"))
    private void wicken$clearPreviousInput(int slot, ItemStack item, CallbackInfo ci) {
        MixingCauldronTile station = (MixingCauldronTile) (Object) this;
        if (slot >= 0 && slot < 8 && station.getLevel() instanceof ServerLevel
                && !ItemStack.matches(station.getItem(slot), item)) {
            WickenWorkstation.clear(station, "batch");
        }
    }

    @Inject(method = "removeItem", remap = true, at = @At("RETURN"))
    private void wicken$inputRemoved(int slot, int count, CallbackInfoReturnable<ItemStack> ci) {
        if (slot >= 0 && slot < 8 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((MixingCauldronTile) (Object) this, "batch");
        }
    }

    @Inject(method = "removeItemNoUpdate", remap = true, at = @At("RETURN"))
    private void wicken$inputTaken(int slot, CallbackInfoReturnable<ItemStack> ci) {
        if (slot >= 0 && slot < 8 && !ci.getReturnValue().isEmpty()) {
            WickenWorkstation.clear((MixingCauldronTile) (Object) this, "batch");
        }
    }

    @WrapMethod(method = "craft")
    private void wicken$observeCommit(Operation<Void> original) {
        MixingCauldronTile station = (MixingCauldronTile) (Object) this;
        if (!(station.getLevel() instanceof ServerLevel) || station.getCrafted()) {
            original.call();
            return;
        }
        var operator = WickenWorkstation.operator(station, "batch", 0, 8);
        wicken$stirRate = WickenAdaptations.benefit(operator, WickenAdaptations.Perk.STIR);
        if (operator == null || station.getCraftDelay() < MixingCauldronTile.craftDelayMax) {
            original.call();
            return;
        }
        ItemStack previous = station.getItem(8).copy();
        var fluidBefore = station.getFluidStack().copy();
        original.call();
        if (!station.getCrafted()) return;
        WickenWorkstation.clear(station, "batch");
        WickenProgress.work(operator, "cauldron/batch", 12, "mixing", 1, 18);
        ItemStack result = station.getItem(8);
        if (!ItemStack.matches(previous, result)) WickenProgress.product(operator, "mix", result, 7);
        var fluid = station.getFluidStack();
        if (!fluid.isEmpty() && !fluid.isFluidEqual(fluidBefore)) {
            var fluidId = ForgeRegistries.FLUIDS.getKey(fluid.getFluid());
            if (fluidId != null) WickenProgress.work(operator, "fluid/" + fluidId, 8, "mixing", 0, 0);
            if (fluid.getTag() != null && fluid.getTag().contains("Potion")) {
                WickenProgress.work(operator, "brew/" + fluid.getTag().getString("Potion"), 6, "mixing", 0, 0);
            }
        }
    }

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 2))
    private int wicken$stir(int rate) {
        MixingCauldronTile station = (MixingCauldronTile) (Object) this;
        if (station.getCrafted() || station.getCraftDelay() <= 0) wicken$stirRemainder = 0;
        if (station.getCrafted() || wicken$stirRate == 0) return rate;
        wicken$stirRemainder += wicken$stirRate;
        int extra = wicken$stirRemainder / 100;
        wicken$stirRemainder %= 100;
        return rate + extra;
    }
}
