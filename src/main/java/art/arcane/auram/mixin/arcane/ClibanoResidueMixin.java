package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ClibanoMainBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ResiduesStorage;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ResiduesStorage.class, remap = false)
abstract class ClibanoResidueMixin {
    @WrapMethod(method = "tick")
    private void arcane$compressed(Level level, ClibanoMainBlockEntity block, Operation<Void> original) {
        var residue = (ResiduesStorage) (Object) this;
        int before = residue.getTotalAmount();
        original.call(level, block);
        if (residue.getTotalAmount() < before) {
            ArcaneProgress.work(ArcaneProgress.owner(block), "clibano/residue", 12, "residue", 1, 12);
        }
    }
}
