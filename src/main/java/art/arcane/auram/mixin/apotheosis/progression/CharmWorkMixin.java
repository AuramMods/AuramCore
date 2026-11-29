package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import dev.shadowsoffire.apotheosis.potion.PotionCharmItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PotionCharmItem.class, remap = false)
abstract class CharmWorkMixin {
    @WrapOperation(method = "inventoryTick", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/server/level/ServerPlayer;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean auram$appliedCharm(ServerPlayer player, MobEffectInstance effect, Operation<Boolean> original,
                                       @Share("applied") LocalBooleanRef applied) {
        boolean accepted = original.call(player, effect);
        applied.set(accepted);
        if (accepted) ApotheologyProgress.charmApplied(player);
        return accepted;
    }

    @WrapOperation(method = "inventoryTick", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$charmWear(ItemStack charm, int damage, RandomSource rand, ServerPlayer player,
                                   Operation<Boolean> original, @Share("applied") LocalBooleanRef applied) {
        int adjusted = applied.get() ? ApotheologyAdaptations.charmWear(player, damage) : damage;
        return original.call(charm, adjusted, rand, player);
    }
}
