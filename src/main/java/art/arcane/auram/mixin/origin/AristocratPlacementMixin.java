package art.arcane.auram.mixin.origin;

import art.arcane.auram.origin.AristocratProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeHooks.class, remap = false)
abstract class AristocratPlacementMixin {
    @WrapOperation(method = "onBlockBreakEvent", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;m_204128_(Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/block/state/pattern/BlockInWorld;)Z"))
    private static boolean auram$permitPeyoteHarvest(ItemStack stack, Registry<Block> blocks, BlockInWorld target,
                                                     Operation<Boolean> canBreak, @Local(argsOnly = true) GameType mode,
                                                     @Local(argsOnly = true) ServerPlayer player) {
        return mode == GameType.ADVENTURE && AristocratProgress.mayHarvestPeyote(player, target.getState())
                || canBreak.call(stack, blocks, target);
    }

    @WrapOperation(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;m_204121_(Lnet/minecraft/core/Registry;Lnet/minecraft/world/level/block/state/pattern/BlockInWorld;)Z"))
    private static boolean auram$allowWorkshopInteractions(ItemStack stack, Registry<Block> blocks, BlockInWorld clicked,
                                                           Operation<Boolean> canPlace,
                                                           @Local(argsOnly = true) UseOnContext context) {
        if (context.getPlayer() instanceof ServerPlayer player && AristocratProgress.adventure(player)
                && auram$workshopInteraction(stack, clicked.getState())) return true;
        return canPlace.call(stack, blocks, clicked);
    }

    @WrapOperation(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/Level;markAndNotifyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;II)V"))
    private static void auram$countCommittedPlacement(Level level, BlockPos pos, LevelChunk chunk, BlockState before,
                                                      BlockState after, int flags, int recursion, Operation<Void> notify,
                                                      @Local(argsOnly = true) UseOnContext context, @Local Item item) {
        notify.call(level, pos, chunk, before, after, flags, recursion);
        if (context.getPlayer() instanceof ServerPlayer player && item instanceof BlockItem
                && !after.isAir() && (!before.is(after.getBlock()) || before != after && before.canBeReplaced(new BlockPlaceContext(context)))) {
            AristocratProgress.manualEdits(player, 1, 0);
        }
    }

    private static boolean auram$workshopInteraction(ItemStack stack, BlockState state) {
        var block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (stack.is(Items.BONE_MEAL)) return AristocratProgress.isPeyote(state);
        if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.parse("mekanism:configurator"))) return false;
        return switch (block.toString()) {
            case "mekanism:basic_energy_cube", "mekanism:basic_universal_cable", "mekanismgenerators:solar_generator",
                    "mekanismgenerators:advanced_solar_generator" -> true;
            default -> false;
        };
    }
}
