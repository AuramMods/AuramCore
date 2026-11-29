package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.item.ArcaneBoneMealItem;
import com.stal111.forbidden_arcanus.core.init.ModBlocks;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ArcaneBoneMealItem.class, remap = false)
abstract class ArcaneCultivationMixin {
    @WrapMethod(method = "useOn", remap = true)
    private InteractionResult arcane$cultivated(UseOnContext context, Operation<InteractionResult> original) {
        var level = context.getLevel();
        var pos = context.getClickedPos();
        boolean wasFarmland = level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.FARMLAND);
        var result = original.call(context);
        if (result.consumesAction() && !level.isClientSide()) {
            ArcaneProgress.work(context.getPlayer(), "cultivate/bonemeal", 7, "cultivation", 1, 14);
            if (wasFarmland && level.getBlockState(pos).is(ModBlocks.MAGICAL_FARMLAND.get())) {
                ArcaneProgress.work(context.getPlayer(), "cultivate/farmland", 8, "cultivation", 0, 0);
            }
        }
        return result;
    }
}
