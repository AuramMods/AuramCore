package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.item.MoonCharmItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(MoonCharmItem.class)
abstract class MoonCharmMixin {
    @WrapOperation(method = "onUseTick", at = @At(value = "INVOKE", remap = false,
            target = "Lart/arcane/witchery/lycanthropy/Lycanthropy;useMoonCharm(Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$observeShift(ServerPlayer player, Operation<Boolean> original,
                                      @Share("shifted") LocalBooleanRef shifted) {
        boolean accepted = original.call(player);
        shifted.set(accepted);
        return accepted;
    }

    @WrapOperation(method = "onUseTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void auram$spareCharm(ItemStack stack, int stock, LivingEntity actor, Consumer<LivingEntity> onBreak,
                                 Operation<Void> original, @Share("shifted") LocalBooleanRef shifted) {
        boolean spared = false;
        if (shifted.get() && actor instanceof ServerPlayer player) {
            spared = WitcheryAdaptations.chance(player, WitcheryAdaptations.Perk.MOON);
            WitcheryProgress.shifted(player);
        }
        if (!spared) original.call(stack, stock, actor, onBreak);
    }
}
