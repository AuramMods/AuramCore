package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidAdaptations;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import elucent.rootsclassic.item.DruidKnifeItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(DruidKnifeItem.class)
abstract class BarkKnifeMixin {
    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/player/Player;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity auram$nativeBark(Player player, ItemStack bark, float height, Operation<ItemEntity> original,
                                       @Share("barkAccepted") LocalBooleanRef accepted) {
        var result = original.call(player, bark, height);
        // Entity.spawnAtLocation constructs an ItemEntity even when its addition is canceled.
        accepted.set(result != null && result.isAddedToWorld());
        return result;
    }

    @WrapOperation(method = "useOn", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private void auram$knifeWear(ItemStack knife, int wear, LivingEntity cutter, Consumer<LivingEntity> onBreak,
                                 Operation<Void> original, @Share("barkAccepted") LocalBooleanRef accepted) {
        boolean harvested = accepted.get() && cutter instanceof Player;
        int chance = harvested ? DruidAdaptations.benefit((Player) cutter, DruidAdaptations.Perk.BARK) : 0;
        if (chance <= 0 || cutter.level().random.nextInt(100) >= chance) original.call(knife, wear, cutter, onBreak);
        if (harvested) DruidProgress.work((Player) cutter, "bark/harvest", 10, "bark", 1, 12);
    }
}
