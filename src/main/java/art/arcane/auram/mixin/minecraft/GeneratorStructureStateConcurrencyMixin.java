package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkGeneratorStructureState.class)
public abstract class GeneratorStructureStateConcurrencyMixin {
    @Unique private volatile boolean auram$positionsPublished;

    @WrapMethod(method = "ensureStructuresGenerated")
    private void auram$publishStructurePositions(Operation<Void> original) {
        if (auram$positionsPublished) return;
        synchronized (this) {
            if (!auram$positionsPublished) {
                original.call();
                auram$positionsPublished = true;
            }
        }
    }
}
