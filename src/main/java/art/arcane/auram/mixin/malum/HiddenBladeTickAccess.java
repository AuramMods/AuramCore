package art.arcane.auram.mixin.malum;

import com.sammy.malum.common.capability.MalumLivingEntityDataCapability;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "com.sammy.malum.common.item.curiosities.curios.sets.weeping.CurioHiddenBladeNecklace", remap = false)
public interface HiddenBladeTickAccess {
    @Invoker("lambda$entityTick$2")
    static void auram$tickCooldown(Level level, LivingEntity entity, MalumLivingEntityDataCapability data) {
        throw new AssertionError();
    }
}
