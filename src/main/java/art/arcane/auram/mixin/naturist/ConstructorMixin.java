package art.arcane.auram.mixin.naturist;

import art.arcane.auram.compat.naturesaura.NaturistProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.ellpeck.naturesaura.blocks.tiles.BlockEntityAutoCrafter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityAutoCrafter.class)
abstract class ConstructorMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", ordinal = 0, target =
            "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$realResult(Level world, Entity entity, Operation<Boolean> original) {
        boolean accepted = original.call(world, entity);
        if (accepted && entity instanceof ItemEntity item && !item.getItem().isEmpty())
            NaturistProgress.work(NaturistProgress.owner((BlockEntityAutoCrafter) (Object) this),
                    "devices/constructor", 14, "auto_crafting", 1, 15);
        return accepted;
    }
}
