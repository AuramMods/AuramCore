package art.arcane.auram.mixin.chef;

import art.arcane.auram.compat.chef.ChefAdaptations;
import art.arcane.auram.compat.chef.ChefProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class FoodEffectMixin {
    @WrapOperation(method = "addEatEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean auram$seasonedMeal(LivingEntity eater, MobEffectInstance effect, Operation<Boolean> original,
                                      @Local(argsOnly = true) ItemStack food) {
        if (!(eater instanceof ServerPlayer player) || !ChefProgress.MOD.equals(BuiltInRegistries.ITEM.getKey(food.getItem()).getNamespace())
                || effect.getDuration() <= 0 || !ChefProgress.isMealEffect(effect.getEffect())) return original.call(eater, effect);
        int percent = ChefAdaptations.benefit(player, ChefAdaptations.Perk.TABLE);
        var applied = effect;
        if (percent > 0) {
            int duration = (int) Math.min(Integer.MAX_VALUE, effect.getDuration() * (100L + percent) / 100);
            applied = new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(),
                    effect.isAmbient(), effect.isVisible(), effect.showIcon());
        }
        boolean accepted = original.call(eater, applied);
        if (accepted) ChefProgress.work(player, "food/effect", 10, "meal_effect", 0, 0);
        return accepted;
    }
}
