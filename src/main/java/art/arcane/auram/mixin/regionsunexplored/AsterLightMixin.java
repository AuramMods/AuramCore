package art.arcane.auram.mixin.regionsunexplored;

import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "net.regions_unexplored.block.RuBlocks", remap = false)
abstract class AsterLightMixin {
    // Regions Unexplored 0.5.6 registers the aster through this supplier.
    @ModifyArg(method = "lambda$addBlocks$56", index = 2, require = 1,
            at = @At(value = "INVOKE", target = "Lnet/regions_unexplored/world/level/block/plant/flower/RuFlowerBlock;<init>("
                    + "Lnet/minecraft/world/effect/MobEffect;ILnet/minecraft/world/level/block/state/BlockBehaviour$Properties;)V"))
    private static BlockBehaviour.Properties auram$removeAsterLight(BlockBehaviour.Properties properties) {
        return properties.lightLevel(state -> 0).emissiveRendering((state, level, pos) -> false);
    }
}
