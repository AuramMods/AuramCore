package art.arcane.auram.mixin.witchery;

import art.arcane.auram.compat.witchery.WitcheryProgress;
import art.arcane.witchery.item.MutandisItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MutandisItem.class, remap = false)
abstract class MutandisWorkMixin {
    @Inject(method = "mutate", at = @At("RETURN"))
    private void auram$recordMutation(UseOnContext context, BlockState before, boolean potted,
                                      CallbackInfoReturnable<InteractionResult> cir) {
        if (!(context.getPlayer() instanceof ServerPlayer player) || !cir.getReturnValue().consumesAction()) return;
        BlockState after = context.getLevel().getBlockState(context.getClickedPos());
        if (after != before) WitcheryProgress.mutated(player, after);
    }
}
