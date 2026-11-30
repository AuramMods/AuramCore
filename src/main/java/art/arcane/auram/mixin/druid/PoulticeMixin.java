package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidAdaptations;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.item.RootsFoodItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RootsFoodItem.class)
abstract class PoulticeMixin {
    @WrapOperation(method = "finishUsingItem", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void auram$poultice(LivingEntity target, float health, Operation<Void> original) {
        float before = target.getHealth();
        int bonus = target instanceof Player player ? DruidAdaptations.benefit(player, DruidAdaptations.Perk.HERBS) : 0;
        original.call(target, health + bonus);
        if (target instanceof Player player && target.getHealth() > before)
            DruidProgress.work(player, "food/poultice", 10, "remedies", 1, 10);
    }
}
