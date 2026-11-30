package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.ritual.rituals.RitualCrafting;
import elucent.rootsclassic.ritual.rituals.RitualEngravedSword;
import elucent.rootsclassic.ritual.rituals.RitualImbuer;
import elucent.rootsclassic.ritual.rituals.RitualSacrifice;
import elucent.rootsclassic.ritual.rituals.RitualSummoning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({RitualCrafting.class, RitualEngravedSword.class, RitualImbuer.class, RitualSacrifice.class, RitualSummoning.class})
abstract class RitualOutputMixin {
    @WrapOperation(method = "doEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$resultDelivered(Level world, Entity output, Operation<Boolean> original, Level level, BlockPos altar) {
        boolean accepted = original.call(world, output);
        if (accepted) DruidProgress.ritualResult(world, altar, output);
        return accepted;
    }
}
