package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistAdaptations;
import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityAnimalSpawner;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityAnimalSpawner.class)
abstract class BirthingMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;ceil(F)I"))
    private int auram$conserve(int amount) {
        return NaturistAdaptations.cost((BlockEntityAnimalSpawner) (Object) this, NaturistAdaptations.Perk.BIRTHING, amount);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$born(Level world, Entity entity, Operation<Boolean> original) {
        boolean accepted = original.call(world, entity);
        if (accepted) NaturistProgress.work(NaturistProgress.owner((BlockEntityAnimalSpawner) (Object) this),
                "devices/birth", 17, "birthing", 2, 14);
        return accepted;
    }
}
