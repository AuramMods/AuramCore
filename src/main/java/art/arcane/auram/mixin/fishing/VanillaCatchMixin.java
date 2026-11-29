package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FishingHook.class)
abstract class VanillaCatchMixin {
    @WrapOperation(method = "retrieve", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$landed(Level level, Entity entity, Operation<Boolean> original, ItemStack rod) {
        boolean accepted = original.call(level, entity);
        if (accepted && entity instanceof ItemEntity item)
            FishingProgress.caught((FishingHook) (Object) this, item.getItem(), rod);
        return accepted;
    }
}
