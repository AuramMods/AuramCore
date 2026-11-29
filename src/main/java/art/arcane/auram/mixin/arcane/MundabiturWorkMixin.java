package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ClibanoMainBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.forge.HephaestusForgeBlockEntity;
import com.stal111.forbidden_arcanus.common.item.mundabitur.MundabiturDustItem;
import com.stal111.forbidden_arcanus.common.item.mundabitur.MundabiturInteraction;
import com.stal111.forbidden_arcanus.common.item.mundabitur.TransformPatternInteraction;
import com.stal111.forbidden_arcanus.core.init.ModBlocks;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MundabiturDustItem.class, remap = false)
abstract class MundabiturWorkMixin {
    @WrapMethod(method = "tryInteract")
    private InteractionResult arcane$applied(Player player, ItemStack stack, Class<?> kind,
                                             MundabiturInteraction.Context context, Operation<InteractionResult> original) {
        InteractionResult result = original.call(player, stack, kind, context);
        if (!result.consumesAction() || player.level().isClientSide()) return result;
        ArcaneProgress.work(player, "dust/use", 8, "dust", 1, 10);
        if (context instanceof TransformPatternInteraction.TransformPatternContext transform) {
            var level = transform.level();
            var pos = transform.pos();
            var block = level.getBlockEntity(pos);
            if (block instanceof HephaestusForgeBlockEntity forge) {
                ArcaneProgress.establishOwner(forge, player);
                ArcaneProgress.work(player, "build/forge", 16, "build", 0, 0);
            } else if (level.getBlockEntity(pos.relative(transform.clickedFace().getOpposite())) instanceof ClibanoMainBlockEntity clibano) {
                ArcaneProgress.establishOwner(clibano, player);
                ArcaneProgress.work(player, "build/clibano", 16, "build", 0, 0);
            } else if (level.getBlockState(pos).is(ModBlocks.ARCANE_CRYSTAL_OBELISK.get())) {
                ArcaneProgress.work(player, "build/obelisk", 11, "build", 0, 0);
            }
        }
        return result;
    }
}
