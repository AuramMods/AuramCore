package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.block.BrazierBlock;
import art.arcane.witchery.block.entity.BrazierBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BrazierBlock.class, remap = false)
abstract class BrazierIgnitionMixin {
    @WrapOperation(method = "strikeFlint", at = @At(value = "INVOKE",
            target = "Lart/arcane/witchery/block/entity/BrazierBlockEntity;ignite()Z"))
    private static boolean auram$attributeBrazier(BrazierBlockEntity brazier, Operation<Boolean> original, Level level, BrazierBlockEntity tile, Player actor) {
        boolean ignited = original.call(brazier);
        if (ignited) WitcheryProgress.setOperator(brazier, actor instanceof ServerPlayer player ? player : null);
        return ignited;
    }
}
