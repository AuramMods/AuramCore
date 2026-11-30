package art.arcane.auram.mixin.druid;

import art.arcane.auram.compat.rootsclassic.DruidAdaptations;
import art.arcane.auram.compat.rootsclassic.DruidProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import elucent.rootsclassic.block.altar.AltarBlockEntity;
import elucent.rootsclassic.recipe.RitualRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(value = AltarBlockEntity.class, remap = false)
abstract class AltarRitualMixin {
    @WrapOperation(method = "activate", at = @At(value = "INVOKE",
            target = "Lelucent/rootsclassic/block/altar/AltarBlockEntity;setProgress(I)V"))
    private void auram$started(AltarBlockEntity altar, int progress, Operation<Void> original,
                               Level level, BlockPos pos, BlockState state, Player operator) {
        DruidProgress.ritualStarted(altar, operator);
        original.call(altar, Math.max(1, progress - DruidAdaptations.benefit(operator, DruidAdaptations.Perk.CIRCLE)));
    }

    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void auram$resume(Level level, BlockPos pos, BlockState state, AltarBlockEntity altar, CallbackInfo ci) {
        DruidProgress.resumeRitual(altar, level);
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lelucent/rootsclassic/recipe/RitualRecipe;doEffect(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/Container;Ljava/util/List;)V"))
    private static void auram$ritualConcluded(RitualRecipe<?> ritual, Level level, BlockPos pos, Container inputs,
                                             List<ItemStack> incense, Operation<Void> original,
                                             Level world, BlockPos center, BlockState state, AltarBlockEntity altar) {
        original.call(ritual, level, pos, inputs, incense);
        DruidProgress.ritualDispatched(altar);
        DruidProgress.clearRitual(altar);
    }
}
