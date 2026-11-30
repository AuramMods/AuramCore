package art.arcane.auram.mixin.theurgy;

import com.klikli_dev.theurgy.content.behaviour.CraftingBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = CraftingBehaviour.class, remap = false)
public interface CraftingBehaviourAccess {
    @Accessor("blockEntity")
    BlockEntity auram$theurgyBlockEntity();
}
