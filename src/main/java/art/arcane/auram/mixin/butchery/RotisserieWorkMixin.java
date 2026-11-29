package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.mcreator.butchery.procedures.PlacecarcassonspitroastProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PlacecarcassonspitroastProcedure.class, remap = false)
abstract class RotisserieWorkMixin {
    @WrapMethod(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V")
    private static void auram$observeSpit(Event event, LevelAccessor world, double x, double y, double z,
                                         Entity actor, Operation<Void> original) {
        var pos = BlockPos.containing(x, y, z);
        var state = world.getBlockState(pos);
        boolean spit = world instanceof ServerLevel && actor instanceof ServerPlayer
                && "wooden_spit_rotisserie".equals(ButcherWorkshop.blockPath(state));
        int before = spit ? ButcherWorkshop.stage(state) : -1;
        original.call(event, world, x, y, z, actor);
        if (!spit) return;
        int after = ButcherWorkshop.stage(world.getBlockState(pos));
        ServerPlayer player = (ServerPlayer) actor;
        if (before == 0 && after == 1) {
            ButcherWorkshop.loadedSpit((ServerLevel) world, pos, player);
            ButcherProgress.work(player, "spit/loaded", 12, 0, 0);
        } else if (before == 2 && after == 0) {
            ButcherProgress.work(player, "spit/cooked", 19, 2, 28);
        }
    }

    @WrapOperation(method = "lambda$execute$2", at = @At(value = "INVOKE",
            target = "Lnet/mcreator/butchery/ButcheryMod;queueServerWork(ILjava/lang/Runnable;)V"))
    private static void auram$extendCookedWindow(int delay, Runnable callback, Operation<Void> original,
                                                LevelAccessor world, double x, double y, double z) {
        var pos = BlockPos.containing(x, y, z);
        original.call(ButcherWorkshop.cookedWindow(world, pos, delay), ButcherWorkshop.burnCurrentRoast(world, pos, callback));
    }
}
