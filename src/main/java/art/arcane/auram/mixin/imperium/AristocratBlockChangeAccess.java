package art.arcane.auram.mixin.imperium;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets = "art.arcane.imperium.edit.RohEditPlan$BlockChange", remap = false)
public interface AristocratBlockChangeAccess {
    @Accessor("state") BlockState auram$state();
}
