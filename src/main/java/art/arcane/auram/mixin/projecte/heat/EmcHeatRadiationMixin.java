package art.arcane.auram.mixin.projecte.heat;

import art.arcane.auram.compat.projecte.ThermalEmcMachine;
import moze_intel.projecte.gameObjs.block_entities.CollectorMK1BlockEntity;
import moze_intel.projecte.gameObjs.block_entities.CondenserBlockEntity;
import nc.init.NCFission;
import nc.radiation.ChunkRadiationSource;
import nc.recipe.SolidFissionRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = {CondenserBlockEntity.class, CollectorMK1BlockEntity.class}, remap = false)
abstract class EmcHeatRadiationMixin implements ChunkRadiationSource {
    @Unique private static final ResourceLocation auram$referenceFuel =
            ResourceLocation.fromNamespaceAndPath("nuclearcraft", "solid_fission/leu_235_oxide");

    @Override
    public double radiationEmission() {
        var machine = (BlockEntity) (Object) this;
        double multiplier = ((ThermalEmcMachine) machine).auram$machineHeat().thermals().radiationMultiplier();
        if (multiplier == 0 || machine.getLevel() == null) return 0;
        var recipe = machine.getLevel().getRecipeManager().byKey(auram$referenceFuel).orElse(null);
        double reference = recipe instanceof SolidFissionRecipe fuel ? fuel.runtimeRadiation()
                : 1.4647403038194445e-05 * NCFission.fuelRadiationMultiplier();
        return multiplier * reference;
    }
}
