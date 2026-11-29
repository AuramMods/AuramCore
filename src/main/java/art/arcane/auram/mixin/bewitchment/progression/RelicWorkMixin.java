package art.arcane.auram.mixin.bewitchment.progression;

import art.arcane.auram.compat.bewitchment.progression.WickedProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {
        "moriyashiine.bewitchment.common.item.CaduceusItem",
        "moriyashiine.bewitchment.common.item.ScepterItem"
}, remap = false)
abstract class RelicWorkMixin {
    @WrapOperation(method = "m_5922_", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$relicCast(Level world, Entity projectile, Operation<Boolean> spawn,
                                   @Local(argsOnly = true) LivingEntity caster, @Local(argsOnly = true) ItemStack stack) {
        boolean spawned = spawn.call(world, projectile);
        if (spawned) WickedProgress.work(caster, "relic/" + WickedProgress.itemPath(stack), 24, 2, 30);
        return spawned;
    }
}
