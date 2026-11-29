package art.arcane.auram.mixin.apotheosis.progression;

import art.arcane.auram.compat.apotheology.ApotheologyAdaptations;
import art.arcane.auram.compat.apotheology.ApotheologyProgress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.shadowsoffire.apotheosis.advancements.ModifierTrigger;
import dev.shadowsoffire.apotheosis.spawn.SpawnerModule;
import dev.shadowsoffire.apotheosis.spawn.modifiers.SpawnerModifier;
import dev.shadowsoffire.apotheosis.spawn.spawner.ApothSpawnerBlock;
import dev.shadowsoffire.apotheosis.spawn.spawner.ApothSpawnerTile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

@Mixin(value = ApothSpawnerBlock.class, remap = false)
abstract class SpawnerWorkMixin {
    @WrapOperation(method = "playerDestroy", remap = true, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private <T extends LivingEntity> void auram$handleSilk(ItemStack tool, int wear, T actor,
                                                          Consumer<T> broke, Operation<Void> original) {
        int adjusted = actor instanceof Player player ? ApotheologyAdaptations.spawnerWear(player, wear) : wear;
        original.call(tool, adjusted, actor, broke);
    }

    @WrapMethod(method = "playerDestroy", remap = true)
    private void auram$retrieved(Level level, Player player, BlockPos pos, BlockState state, BlockEntity tile,
                                 ItemStack tool, Operation<Void> original) {
        boolean silk = tile instanceof ApothSpawnerTile && SpawnerModule.spawnerSilkLevel >= 0
                && tool.getEnchantmentLevel(Enchantments.SILK_TOUCH) >= SpawnerModule.spawnerSilkLevel;
        original.call(level, player, pos, state, tile, tool);
        if (silk && !level.isClientSide) ApotheologyProgress.spawnerHarvest(player);
    }

    @WrapOperation(method = "use", remap = true, at = @At(value = "INVOKE", remap = false,
            target = "Ldev/shadowsoffire/apotheosis/advancements/ModifierTrigger;trigger(Lnet/minecraft/server/level/ServerPlayer;Ldev/shadowsoffire/apotheosis/spawn/spawner/ApothSpawnerTile;Ldev/shadowsoffire/apotheosis/spawn/modifiers/SpawnerModifier;)V"))
    private void auram$modified(ModifierTrigger trigger, ServerPlayer player, ApothSpawnerTile tile,
                                SpawnerModifier modifier, Operation<Void> original) {
        original.call(trigger, player, tile, modifier);
        ApotheologyProgress.spawnerModified(player, modifier.getId());
    }
}
