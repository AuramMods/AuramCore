package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.item.BolineItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

@Mixin(value = BolineItem.class, remap = false)
abstract class BolineWorkMixin {
    @WrapOperation(method = "cutBlock", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private static void auram$spareBoline(ItemStack stack, int stock, LivingEntity actor, Consumer<LivingEntity> onBreak,
                                         Operation<Void> original) {
        if (!(actor instanceof ServerPlayer player) || !WitcheryAdaptations.chance(player, WitcheryAdaptations.Perk.HEDGE)) {
            original.call(stack, stock, actor, onBreak);
        }
    }

    @Inject(method = "cutBlock", at = @At("RETURN"))
    private static void auram$recordCut(ServerLevel level, BlockPos pos, BlockState state, Player actor,
                                        InteractionHand hand, boolean mining, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && actor instanceof ServerPlayer player) WitcheryProgress.cut(player);
    }
}
