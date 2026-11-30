package art.arcane.auram.mixin.theurgy;

import art.arcane.auram.compat.theurgy.TheurgyAdaptations;
import art.arcane.auram.compat.theurgy.TheurgyProgress;
import com.klikli_dev.theurgy.content.item.DivinationRodItem;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DivinationRodItem.class)
abstract class DivinationWorkMixin {
    @ModifyReturnValue(method = "useOn", at = @At("RETURN"))
    private InteractionResult auram$recordAttunement(InteractionResult result, UseOnContext context) {
        if (result == InteractionResult.SUCCESS && !context.getLevel().isClientSide) {
            TheurgyProgress.attuned(context.getPlayer());
        }
        return result;
    }

    @WrapOperation(method = "finishUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$chargeSurvey(ItemStack rod, int wear, RandomSource random, ServerPlayer damageRecipient,
                                     Operation<Boolean> original, ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof ServerPlayer player)) return original.call(rod, wear, random, damageRecipient);
        int chance = TheurgyAdaptations.benefit(player, TheurgyAdaptations.Perk.DOWSING);
        boolean spare = chance > 0 && random.nextInt(100) < chance;
        boolean broken = !spare && original.call(rod, wear, random, damageRecipient);
        TheurgyProgress.scanned(player, rod);
        return broken;
    }
}
