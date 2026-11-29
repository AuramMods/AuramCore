package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.mcreator.butchery.procedures.FillsaltbasinProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = FillsaltbasinProcedure.class, remap = false)
abstract class BasinFillMixin {
    @WrapMethod(method = "execute")
    private static void auram$basinFilled(LevelAccessor world, double x, double y, double z, Entity actor,
                                         Operation<Void> original) {
        var pos = BlockPos.containing(x, y, z);
        int before = world instanceof ServerLevel ? ButcherWorkshop.fluid(world, pos) : 0;
        original.call(world, x, y, z, actor);
        if (world instanceof ServerLevel level && actor instanceof ServerPlayer player
                && ButcherWorkshop.fluid(world, pos) > before) {
            ButcherWorkshop.filledBasin(player, level, pos);
        }
    }
}
