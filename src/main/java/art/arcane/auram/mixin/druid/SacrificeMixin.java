package art.arcane.auram.mixin.druid;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import elucent.rootsclassic.ritual.rituals.RitualSacrifice;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(RitualSacrifice.class)
abstract class SacrificeMixin {
    @ModifyExpressionValue(method = "doEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private List<LivingEntity> auram$singleEligibleVictim(List<LivingEntity> nearby) {
        // The ritual damages index zero while iterating the list and produces food for every match.
        return nearby.stream().filter(target -> !(target instanceof Player) && target.isAlive()).limit(1).toList();
    }
}
