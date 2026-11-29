package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.mcreator.butchery.procedures.BasincollectsaltProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BasincollectsaltProcedure.class, remap = false)
abstract class BasinCollectionMixin {
    @WrapMethod(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V")
    private static void auram$saltCollected(Event event, LevelAccessor world, double x, double y, double z,
                                           BlockState state, Entity actor, Operation<Void> original) {
        var pos = BlockPos.containing(x, y, z);
        int before = actor instanceof ServerPlayer ? ButcherWorkshop.count(world, pos, 0) : 0;
        original.call(event, world, x, y, z, state, actor);
        if (actor instanceof ServerPlayer player && before > 0 && ButcherWorkshop.count(world, pos, 0) < before) {
            ButcherProgress.work(player, "basin/salt", 14, 2, 34);
        }
    }
}
