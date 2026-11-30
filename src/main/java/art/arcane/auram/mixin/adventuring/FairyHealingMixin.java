package art.arcane.auram.mixin.adventuring;

import art.arcane.auram.compat.terramity.AdventuringAdaptations;
import art.arcane.auram.compat.terramity.AdventuringProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.mcreator.terramity.procedures.PinkFairyBottleRightclickedProcedure", remap = false)
public abstract class FairyHealingMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;setItemInHand(Lnet/minecraft/world/InteractionHand;"
            + "Lnet/minecraft/world/item/ItemStack;)V", remap = true))
    private static void auram$checkConsumedFairy(LivingEntity actor, InteractionHand hand, ItemStack bottle,
                                                 Operation<Void> original, @Share("consumed") LocalBooleanRef consumed) {
        var previous = BuiltInRegistries.ITEM.getKey(actor.getItemInHand(hand).getItem());
        original.call(actor, hand, bottle);
        consumed.set(AdventuringProgress.id("pink_fairy_bottle").equals(previous) && actor.getItemInHand(hand).is(Items.GLASS_BOTTLE));
    }

    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V", remap = true))
    private static void auram$improveFairyHeal(LivingEntity actor, float requested, Operation<Void> original,
                                               @Share("consumed") LocalBooleanRef consumed) {
        float before = actor.getHealth();
        if (!(actor instanceof ServerPlayer player) || !consumed.get() || before >= actor.getMaxHealth() || requested <= before) {
            original.call(actor, requested);
            return;
        }

        int bonus = AdventuringAdaptations.benefit(player, AdventuringAdaptations.Perk.FAIRY);
        original.call(actor, Math.min(actor.getMaxHealth(), requested + bonus));
        if (actor.getHealth() > before) AdventuringProgress.work(player, "fairy/healed", 12, "fairies", 1, 12);
    }
}
