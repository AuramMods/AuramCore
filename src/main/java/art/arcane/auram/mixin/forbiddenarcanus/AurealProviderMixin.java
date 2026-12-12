package art.arcane.auram.mixin.forbiddenarcanus;

import com.stal111.forbidden_arcanus.common.aureal.capability.AurealProvider;
import com.stal111.forbidden_arcanus.common.aureal.capability.IAureal;
import net.minecraft.core.Direction;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;

@Pseudo
@Mixin(targets = "com.stal111.forbidden_arcanus.common.aureal.capability.AurealProvider", remap = false)
abstract class AurealProviderMixin {
    @Shadow @Final private IAureal instance;

    /**
     * @author Auram
     * @reason Create the per-query aureal wrapper only for matching requests.
     */
    @Overwrite
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        var aureal = AurealProvider.CAPABILITY;
        if (cap != aureal) return LazyOptional.empty();
        return aureal.orEmpty(cap, LazyOptional.of(() -> instance));
    }
}
