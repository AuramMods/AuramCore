package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.BlockProjectileGenerator;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityProjectileGenerator;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlockProjectileGenerator.class, remap = false)
abstract class ProjectileGenerationMixin {
    @WrapOperation(method = "onProjectileImpact", at = @At(value = "INVOKE", target =
            "Lde/ellpeck/naturesaura/blocks/tiles/BlockEntityProjectileGenerator;generateAura(I)V"))
    private void auram$converted(BlockEntityProjectileGenerator generator, int units, Operation<Void> original,
                                 ProjectileImpactEvent event) {
        original.call(generator, units);
        var actor = event.getProjectile().getOwner() instanceof Player player ? player : NaturistProgress.owner(generator);
        if (units > 0) NaturistProgress.work(actor, "generation/projectile", 11, "generation", 1, 16);
    }
}
