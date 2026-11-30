package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneAdaptations;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.stal111.forbidden_arcanus.common.block.entity.ArcaneCrystalObeliskBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.forge.HephaestusForgeBlockEntity;
import com.stal111.forbidden_arcanus.common.block.entity.forge.essence.EssenceManager;
import com.stal111.forbidden_arcanus.common.block.entity.forge.essence.EssenceType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ArcaneCrystalObeliskBlockEntity.class, remap = false)
abstract class ObeliskPulseMixin {
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/stal111/forbidden_arcanus/common/block/entity/forge/essence/EssenceManager;increaseEssence(Lcom/stal111/forbidden_arcanus/common/block/entity/forge/essence/EssenceType;I)V"))
    private static void arcane$attunedPulse(EssenceManager manager, EssenceType type, int amount, Operation<Void> original,
                                            Level level, BlockPos pos, BlockState state, ArcaneCrystalObeliskBlockEntity obelisk,
                                            @Local HephaestusForgeBlockEntity forge) {
        var owner = ArcaneProgress.owner(forge);
        if (owner == null) {
            original.call(manager, type, amount);
            return;
        }
        int extraPerFourPulses = ArcaneAdaptations.benefit(owner, ArcaneAdaptations.Perk.OBELISK);
        int phase = (int) ((level.getGameTime() / 100 + pos.asLong()) & 3);
        int extra = extraPerFourPulses / 4 + (phase < extraPerFourPulses % 4 ? 1 : 0);
        int before = manager.getEssence(type);
        original.call(manager, type, amount + extra);
        if (manager.getEssence(type) > before) ArcaneProgress.work(owner, "obelisk/deposit", 11, "obelisk", 0, 0);
    }
}
