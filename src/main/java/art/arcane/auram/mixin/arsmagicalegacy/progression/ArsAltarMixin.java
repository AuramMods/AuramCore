package art.arcane.auram.mixin.arsmagicalegacy.progression;

import art.arcane.auram.compat.ars.ArsProgress;
import com.github.minecraftschurlimods.arsmagicalegacy.common.block.altar.AltarCoreBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AltarCoreBlockEntity.class, remap = false)
public class ArsAltarMixin {
    @WrapOperation(method = "finishRecipe", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$markFinishedSpell(Level level, Entity output, Operation<Boolean> original) {
        if (output instanceof ItemEntity item) {
            var altar = (AltarCoreBlockEntity) (Object) this;
            item.getPersistentData().putInt(ArsProgress.ALTAR_ORIGIN, altar.getPowerLevel());
        }
        return original.call(level, output);
    }
}
