package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismAdaptations;
import art.arcane.auram.compat.mysticism.MysticismFields;
import art.arcane.auram.compat.mysticism.MysticismProgress;
import com.blakebr0.cucumber.item.BaseWateringCanItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BaseWateringCanItem.class, remap = false)
abstract class WateringCanMixin {
    @WrapMethod(method = "doWater")
    private InteractionResult auram$noteGrowth(ItemStack stack, Level level, Player actor, BlockPos pos,
                                               Direction side, Operation<InteractionResult> original) {
        if (!(actor instanceof ServerPlayer player)) return original.call(stack, level, actor, pos, side);
        BlockPos crop = MysticismFields.wateringTarget(level, pos, stack);
        int age = MysticismFields.age(level, crop);
        var result = original.call(stack, level, actor, pos, side);
        if (age >= 0 && MysticismFields.age(level, crop) > age) {
            MysticismProgress.work(player, "field/watered", 12, "watering", 1, 18);
        }
        return result;
    }

    @WrapOperation(method = "doWater", at = @At(value = "INVOKE",
            target = "Lcom/blakebr0/cucumber/item/BaseWateringCanItem;getThrottleTicks(Lnet/minecraft/world/entity/player/Player;)I"),
            require = 1)
    private int auram$wateringCadence(Player actor, Operation<Integer> original, ItemStack stack, Level level,
                                      Player contextActor, BlockPos pos, Direction side) {
        int base = original.call(actor);
        if (!(actor instanceof ServerPlayer player)
                || MysticismFields.age(level, MysticismFields.wateringTarget(level, pos, stack)) < 0) return base;
        int rankCooldown = MysticismAdaptations.benefit(player, MysticismAdaptations.Perk.WATER);
        return rankCooldown > 0 ? Math.min(base, rankCooldown) : base;
    }
}
