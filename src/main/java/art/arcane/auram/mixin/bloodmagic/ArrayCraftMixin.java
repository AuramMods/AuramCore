package art.arcane.auram.mixin.bloodmagic;

import art.arcane.auram.compat.bloodmagic.BloodMagicProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import wayoftime.bloodmagic.common.tile.TileAlchemyArray;
import wayoftime.bloodmagic.common.alchemyarray.AlchemyArrayEffect;

@Mixin(value = TileAlchemyArray.class, remap = false)
abstract class ArrayCraftMixin {
    @WrapOperation(method = "attemptCraft", at = @At(value = "INVOKE",
            target = "Lwayoftime/bloodmagic/common/alchemyarray/AlchemyArrayEffect;update(Lwayoftime/bloodmagic/common/tile/TileAlchemyArray;I)Z"))
    private boolean auram$awardFinishedArray(AlchemyArrayEffect effect, TileAlchemyArray array, int tick,
                                             Operation<Boolean> original) {
        boolean finished = original.call(effect, array, tick);
        if (finished) BloodMagicProgress.arrayCraft(array);
        return finished;
    }
}
