package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryAdaptations;
import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.entity.KettleBlockEntity;
import art.arcane.witchery.brewing.KettleRecipe;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KettleBlockEntity.class, remap = false)
abstract class KettleWorkMixin {
    @Shadow protected abstract KettleRecipe finishedRecipe();

    @WrapMethod(method = "bottleBrew(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/InteractionHand;)Z")
    private boolean auram$bottleKettle(ServerPlayer player, InteractionHand hand, Operation<Boolean> original) {
        KettleRecipe recipe = finishedRecipe();
        boolean bottled = original.call(player, hand);
        if (bottled) WitcheryProgress.bottledKettle(player, recipe == null ? null : recipe.id());
        return bottled;
    }

    @Inject(method = "prepareServing", at = @At("RETURN"))
    private void auram$extraServing(ServerPlayer player, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack serving = cir.getReturnValue();
        if (serving.isEmpty() || serving.getCount() >= serving.getMaxStackSize()) return;
        KettleRecipe recipe = finishedRecipe();
        if (recipe != null && recipe.bottlingBonus() > 0
                && WitcheryAdaptations.chance(player, WitcheryAdaptations.Perk.KETTLE)) serving.grow(1);
    }
}
