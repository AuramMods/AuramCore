package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultAdaptations;
import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.item.spirit.SpiritHealingItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpiritHealingItem.class)
abstract class SpiritHealingMixin {
    @WrapOperation(method = "interactLivingEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void auram$care(LivingEntity spirit, float nativeHealing, Operation<Void> original,
                           ItemStack reagent, Player actor) {
        int bonus = nativeHealing > 0 ? OccultAdaptations.benefit(actor, OccultAdaptations.Perk.TENDER) : 0;
        original.call(spirit, nativeHealing + bonus);
    }

    @WrapMethod(method = "interactLivingEntity")
    private InteractionResult auram$healed(ItemStack reagent, Player actor, LivingEntity spirit,
                                           InteractionHand hand, Operation<InteractionResult> original) {
        float before = spirit.getHealth();
        int amount = reagent.getCount();
        InteractionResult result = original.call(reagent, actor, spirit, hand);
        if (actor instanceof ServerPlayer player && result.consumesAction() && amount > reagent.getCount()
                && spirit.getHealth() > before) OccultProgress.healed(player);
        return result;
    }
}
