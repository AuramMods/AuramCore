package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultAdaptations;
import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.blockentity.GoldenSacrificialBowlBlockEntity;
import com.klikli_dev.occultism.common.ritual.Ritual;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GoldenSacrificialBowlBlockEntity.class)
abstract class RitualBowlMixin {
    @Shadow(remap = false) public ServerPlayer castingPlayer;

    @WrapOperation(method = "tick", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/common/ForgeConfigSpec$DoubleValue;get()Ljava/lang/Object;", remap = false))
    private Object auram$shorterCadence(ForgeConfigSpec.DoubleValue value, Operation<Object> original) {
        double cadence = (Double) original.call(value);
        int reduction = OccultAdaptations.benefit(this.castingPlayer, OccultAdaptations.Perk.RITES);
        return reduction == 0 ? cadence : Math.max(0.05D, cadence * ((100 - reduction) / 100D));
    }

    @WrapOperation(method = "stopRitual", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/klikli_dev/occultism/common/ritual/Ritual;finish(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lcom/klikli_dev/occultism/common/blockentity/GoldenSacrificialBowlBlockEntity;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/item/ItemStack;)V"))
    private void auram$paidRitual(Ritual ritual, Level level, BlockPos pos, GoldenSacrificialBowlBlockEntity bowl,
                                  ServerPlayer player, ItemStack activation, Operation<Void> original) {
        original.call(ritual, level, pos, bowl, player, activation);
        OccultProgress.ritual(player, ritual);
    }
}
