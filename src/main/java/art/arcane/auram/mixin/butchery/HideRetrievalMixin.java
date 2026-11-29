package art.arcane.auram.mixin.butchery;

import art.arcane.auram.compat.butchery.ButcherProgress;
import art.arcane.auram.compat.butchery.ButcherWorkshop;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net.mcreator.butchery.procedures.RetrieveskinProcedure", remap = false)
abstract class HideRetrievalMixin {
    @WrapMethod(method = "execute(Lnet/minecraftforge/eventbus/api/Event;Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/entity/Entity;)V")
    private static void auram$leatherFromRack(Event event, LevelAccessor world, double x, double y, double z,
                                             BlockState state, Entity actor, Operation<Void> original) {
        var pos = BlockPos.containing(x, y, z);
        boolean cured = actor instanceof ServerPlayer && world instanceof ServerLevel && ButcherWorkshop.stage(state) == 30
                && "skin_rack".equals(ButcherWorkshop.blockPath(state));
        original.call(event, world, x, y, z, state, actor);
        if (cured && ButcherWorkshop.stage(world.getBlockState(pos)) != 30) {
            ButcherProgress.work((ServerPlayer) actor, "rack/leather", 18, 2, 32);
        }
    }
}
