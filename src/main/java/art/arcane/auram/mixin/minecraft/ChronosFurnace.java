package art.arcane.auram.mixin.minecraft;

import art.arcane.auram.chronos.Chronos;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AbstractFurnaceBlockEntity.class)
abstract class ChronosFurnace {
    @Shadow int litTime;
    @Shadow int cookingProgress;
    @Shadow int cookingTotalTime;

    @Unique private String auram$state(AbstractFurnaceBlockEntity furnace) {
        return litTime + ":" + cookingProgress + ":" + cookingTotalTime + ":" + furnace.getItem(0).getCount()
                + ":" + furnace.getItem(1).getCount() + ":" + furnace.getItem(2).getCount();
    }

    @WrapMethod(method = "serverTick")
    private static void auram$trace(Level world, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity furnace,
                                    Operation<Void> original) {
        Chronos.Site site = furnace.getClass() == SmokerBlockEntity.class ? Chronos.Site.SMOKER : Chronos.Site.FURNACE;
        var runtime = Chronos.current(world, site);
        if (runtime == null || site == Chronos.Site.FURNACE && furnace.getClass() != FurnaceBlockEntity.class) {
            original.call(world, pos, state, furnace);
            return;
        }
        var fields = (ChronosFurnace) (Object) furnace;
        String before = runtime.recording() ? fields.auram$state(furnace) : null;
        long start = System.nanoTime();
        original.call(world, pos, state, furnace);
        long end = System.nanoTime();
        runtime.record(world, pos, furnace, site, start, end, 1, before,
                runtime.recording() ? fields.auram$state(furnace) : null, "native");
    }
}
