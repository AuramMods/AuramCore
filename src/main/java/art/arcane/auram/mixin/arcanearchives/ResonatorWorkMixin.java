package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveAdaptations;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.progression.RadiantResonatorBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RadiantResonatorBlockEntity.class)
abstract class ResonatorWorkMixin {
    @WrapOperation(method = "advanceGrowth", remap = false, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lcom/aranaira/arcanearchives/progression/RadiantResonatorBlockEntity;growth:I", ordinal = 0))
    private void auram$bonusGrowth(RadiantResonatorBlockEntity resonator, int next, Operation<Void> original,
                                 ServerLevel level, BlockPos position, BlockState output) {
        int growth = next == Integer.MAX_VALUE ? next : next - 1 + ArchiveAdaptations.growthStep(resonator, level);
        original.call(resonator, growth);
    }

    @Inject(method = "advanceGrowth", remap = false, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Lcom/aranaira/arcanearchives/progression/RadiantResonatorBlockEntity;grownOutput:Lnet/minecraft/world/level/block/state/BlockState;", shift = At.Shift.AFTER))
    private void auram$grown(ServerLevel level, BlockPos position, BlockState output, CallbackInfo ci) {
        ArchiveProgress.grewQuartz((RadiantResonatorBlockEntity) (Object) this);
    }
}
