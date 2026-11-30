package art.arcane.auram.mixin.druid;

import elucent.rootsclassic.mutation.MutagenRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = MutagenRecipe.class, remap = false)
abstract class MutagenIngredientsMixin {
    @Shadow @Final List<ItemStack> inputs;

    @Inject(method = "matches", at = @At("HEAD"), cancellable = true)
    private void auram$completeReagents(List<ItemStack> nearby, Level level, BlockPos pos, Player player,
                                        CallbackInfoReturnable<Boolean> cir) {
        if (nearby.size() != inputs.size()) cir.setReturnValue(false);
    }
}
