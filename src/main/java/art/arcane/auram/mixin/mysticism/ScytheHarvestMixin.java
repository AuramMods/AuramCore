package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismFields;
import com.blakebr0.cucumber.item.tool.BaseScytheItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

import java.util.concurrent.atomic.AtomicBoolean;

@Mixin(value = BaseScytheItem.class, remap = false)
abstract class ScytheHarvestMixin {
    @WrapMethod(method = "harvest")
    private static void auram$nativeHarvestOwner(Player player, Level level, BlockPos pos, BlockState previous,
                                                 BlockState replacement, Item seed, ItemStack tool, AtomicBoolean harvested,
                                                 Operation<Void> original) {
        MysticismFields.withScythePlayer(player,
                () -> original.call(player, level, pos, previous, replacement, seed, tool, harvested));
    }
}
