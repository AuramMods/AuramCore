package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.block.mortar.MortarBlockEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MortarBlockEntity.class)
abstract class MortarMixin {
    @WrapOperation(method = "tryActivateRecipe", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$ground(Level level, Entity output, Operation<Boolean> original, Player player) {
        boolean accepted = original.call(level, output);
        if (accepted && output instanceof ItemEntity item) DruidProgress.powder(player, item.getItem());
        return accepted;
    }
}
