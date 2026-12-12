package art.arcane.auram.mixin.malum;

import com.sammy.malum.common.capability.MalumLivingEntityDataCapability;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.sammy.malum.common.capability.MalumLivingEntityDataCapability", remap = false)
abstract class LivingEntityCapabilityMixin {
    /**
     * @author Auram
     * @reason Construct a fresh unattached capability only for an entity that needs the fallback.
     */
    @Overwrite
    public static MalumLivingEntityDataCapability getCapability(LivingEntity entity) {
        return entity.getCapability(MalumLivingEntityDataCapability.CAPABILITY).orElseGet(MalumLivingEntityDataCapability::new);
    }
}
