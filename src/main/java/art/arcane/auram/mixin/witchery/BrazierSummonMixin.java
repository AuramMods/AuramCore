package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.crafting.BrazierRecipe;
import art.arcane.witchery.entity.SpectralUndead;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BrazierRecipe.class, remap = false)
abstract class BrazierSummonMixin {
    @WrapOperation(method = "finish", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lart/arcane/witchery/entity/SpectralUndead;summonNear(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lart/arcane/witchery/entity/SpectralUndead$Kind;Lart/arcane/witchery/entity/SpectralUndead$Summoning;)Lart/arcane/witchery/entity/SpectralUndead;"))
    private SpectralUndead auram$recordSpectralSummon(ServerLevel level, BlockPos pos, SpectralUndead.Kind kind,
                                                     SpectralUndead.Summoning source, Operation<SpectralUndead> original) {
        SpectralUndead summoned = original.call(level, pos, kind, source);
        if (summoned != null) WitcheryProgress.finishedBrazier(level.getBlockEntity(pos), kind.name());
        return summoned;
    }
}
