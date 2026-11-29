package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismFields;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import com.blakebr0.mysticalagriculture.item.MysticalFertilizerItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = MysticalFertilizerItem.class, remap = false)
abstract class FertilizerWorkMixin {
    @WrapMethod(method = "applyFertilizer")
    private static boolean auram$noteFertilizedCrop(ItemStack stack, Level level, BlockPos pos, Player actor,
                                                   Operation<Boolean> original) {
        int before = actor instanceof ServerPlayer ? MysticismFields.age(level, pos) : -1;
        boolean result = original.call(stack, level, pos, actor);
        if (result && before >= 0 && actor instanceof ServerPlayer player && MysticismFields.age(level, pos) > before) {
            MysticismProgress.work(player, "field/fertilized", 12, "fertilizing", 1, 20);
        }
        return result;
    }
}
