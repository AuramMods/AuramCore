package art.arcane.auram.mixin.carcass;

import art.arcane.auram.compat.butchery.WeightedCarcass;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.eventbus.api.Event;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "net.mcreator.butchery.procedures.Weightedcarcasslevel1Procedure", remap = false)
abstract class WeightLevel1Mixin {
    /**
     * @author cyberpwn
     * @reason Skip ineligible inventories and test the live stacks in slot order.
     */
    @Overwrite
    private static void execute(Event event, LevelAccessor world, Entity entity) {
        WeightedCarcass.LEVEL_ONE.apply(entity);
    }
}
