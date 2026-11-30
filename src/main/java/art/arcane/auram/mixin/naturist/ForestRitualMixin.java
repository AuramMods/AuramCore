package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistAdaptations;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityWoodStand;
import de.ellpeck.naturesaura.recipes.TreeRitualRecipe;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(BlockEntityWoodStand.class)
abstract class ForestRitualMixin {
    @Shadow(remap = false) private TreeRitualRecipe recipe;

    @ModifyConstant(method = "tick", constant = @Constant(intValue = 5), remap = false)
    private int auram$rhythm(int pulse) {
        var stand = (BlockEntityWoodStand) (Object) this;
        int rankValue = NaturistAdaptations.benefit(NaturistProgress.owner(stand), NaturistAdaptations.Perk.RHYTHM);
        // Even a short custom ritual must visit its midpoint before it can reach completion.
        return rankValue > 0 && recipe != null && recipe.time >= 16 ? rankValue : pulse;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$finished(Level world, Entity entity, Operation<Boolean> original) {
        boolean accepted = original.call(world, entity);
        if (accepted && entity instanceof ItemEntity item)
            NaturistProgress.ritual((BlockEntityWoodStand) (Object) this, recipe, item.getItem());
        return accepted;
    }
}
