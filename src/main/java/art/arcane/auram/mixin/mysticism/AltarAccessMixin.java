package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismContributions;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import com.blakebr0.cucumber.tileentity.BaseInventoryTileEntity;
import com.blakebr0.mysticalagriculture.block.AwakeningAltarBlock;
import com.blakebr0.mysticalagriculture.block.InfusionAltarBlock;
import com.blakebr0.mysticalagriculture.tileentity.AwakeningAltarTileEntity;
import com.blakebr0.mysticalagriculture.tileentity.InfusionAltarTileEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({InfusionAltarBlock.class, AwakeningAltarBlock.class})
abstract class AltarAccessMixin {
    @WrapMethod(method = "use")
    private InteractionResult auram$altarTransaction(BlockState state, Level level, BlockPos pos, Player actor,
                                                      InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original) {
        if (!(actor instanceof ServerPlayer player)
                || !(level.getBlockEntity(pos) instanceof BaseInventoryTileEntity altar)) {
            return original.call(state, level, pos, actor, hand, hit);
        }
        var inventory = altar.getInventory();
        ItemStack input = inventory.getStackInSlot(0).copy();
        var result = original.call(state, level, pos, actor, hand, hit);
        if (!result.consumesAction()) return result;

        var remainingInput = inventory.getStackInSlot(0);
        if (input.isEmpty() && !remainingInput.isEmpty()) {
            MysticismContributions.supply(altar, player, remainingInput);
        } else if (!input.isEmpty() && remainingInput.isEmpty()) {
            MysticismContributions.clear(altar);
        }

        return result;
    }

    @WrapOperation(method = "use", at = {
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 0, remap = false),
            @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;m_7967_(Lnet/minecraft/world/entity/Entity;)Z", ordinal = 0, remap = false)
    }, require = 1)
    private boolean auram$collectedAltarOutput(Level world, Entity entity, Operation<Boolean> original,
                                              BlockState state, Level level, BlockPos pos, Player actor,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean accepted = original.call(world, entity);
        if (!accepted || !(actor instanceof ServerPlayer player) || !(entity instanceof ItemEntity drop)) return accepted;

        var id = MysticismProgress.itemId(drop.getItem());
        if (level.getBlockEntity(pos) instanceof AwakeningAltarTileEntity) {
            MysticismProgress.work(player, "altar/awakened", 24, "awakening", 3, 30);
            MysticismProgress.work(player, "awakening/" + id, 8, "awakening", 0, 0);
        } else if (level.getBlockEntity(pos) instanceof InfusionAltarTileEntity) {
            MysticismProgress.work(player, "altar/infused", 14, "infusion", 2, 36);
            if (id.getPath().endsWith("_seeds")) {
                MysticismProgress.work(player, "altar/seed", 12, "infusion", 0, 0);
                MysticismProgress.work(player, "infusion/" + id.getPath(), 6, "infusion", 0, 0);
            }
        }
        return accepted;
    }
}
