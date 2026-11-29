package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.common.item.QuantumCatcherItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = QuantumCatcherItem.class, remap = false)
abstract class QuantumCatcherMixin {
    @WrapMethod(method = "onEntityInteract")
    private InteractionResult arcane$caught(ItemStack stack, Player player, LivingEntity target, InteractionHand hand,
                                            Operation<InteractionResult> original) {
        boolean alive = target.isAlive();
        var result = original.call(stack, player, target, hand);
        if (alive && target.isRemoved() && result.consumesAction()) {
            ArcaneProgress.work(player, "quantum/capture", 11, "quantum", 1, 12);
        }
        return result;
    }

    @WrapOperation(method = "useOn", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean arcane$released(Level level, Entity entity, Operation<Boolean> original, UseOnContext context) {
        boolean added = original.call(level, entity);
        if (added) ArcaneProgress.work(context.getPlayer(), "quantum/release", 8, "quantum", 1, 12);
        return added;
    }
}
