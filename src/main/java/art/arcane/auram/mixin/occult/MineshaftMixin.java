package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.blockentity.DimensionalMineshaftBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DimensionalMineshaftBlockEntity.class)
abstract class MineshaftMixin {
    @Inject(method = "mine", at = @At("HEAD"), remap = false)
    private void auram$begin(CallbackInfo ci, @Share("owner") LocalRef<ServerPlayer> owner,
                              @Share("previousItems") LocalIntRef previous) {
        var machine = (DimensionalMineshaftBlockEntity) (Object) this;
        ServerPlayer player = OccultProgress.minerOwner(machine);
        owner.set(player);
        if (player != null) previous.set(auram$items(machine));
    }

    @WrapOperation(method = "mine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$paidMining(ItemStack lamp, int amount, RandomSource random, ServerPlayer vanillaActor,
                                     Operation<Boolean> original, @Share("owner") LocalRef<ServerPlayer> owner,
                                     @Share("previousItems") LocalIntRef previous) {
        var machine = (DimensionalMineshaftBlockEntity) (Object) this;
        if (owner.get() != null && auram$items(machine) > previous.get() && OccultProgress.mined(owner.get(), lamp))
            return false;
        return original.call(lamp, amount, random, vanillaActor);
    }

    @Unique
    private static int auram$items(DimensionalMineshaftBlockEntity machine) {
        var output = machine.outputHandler.orElse(null);
        if (output == null) return 0;
        int count = 0;
        for (int slot = 0; slot < output.getSlots(); slot++) count += output.getStackInSlot(slot).getCount();
        return count;
    }
}
