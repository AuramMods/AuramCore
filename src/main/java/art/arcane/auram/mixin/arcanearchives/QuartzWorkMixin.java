package art.arcane.auram.mixin.arcanearchives;

import art.arcane.auram.compat.arcanearchives.ArchiveAdaptations;
import art.arcane.auram.compat.arcanearchives.ArchiveProgress;
import com.aranaira.arcanearchives.progression.QuartzBashingRule;
import com.aranaira.arcanearchives.progression.RawQuartzItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RawQuartzItem.class)
abstract class QuartzWorkMixin {
    @WrapOperation(method = "bashOnBlock", remap = false, at = @At(value = "INVOKE",
            target = "Lcom/aranaira/arcanearchives/progression/QuartzBashingRule;roll(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack auram$slivers(QuartzBashingRule rule, ItemStack input, RandomSource random,
                                          Operation<ItemStack> operation, PlayerInteractEvent.LeftClickBlock event) {
        int before = input.getCount();
        var output = operation.call(rule, input, random);
        return ArchiveAdaptations.afterBashing(event.getEntity(), output, input.getCount() < before);
    }

    @WrapOperation(method = "bashOnBlock", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z", remap = true))
    private static boolean auram$shardsSpawned(ServerLevel level, Entity shard, Operation<Boolean> operation,
                                              PlayerInteractEvent.LeftClickBlock event) {
        boolean spawned = operation.call(level, shard);
        if (spawned) ArchiveProgress.bashed(event.getEntity());
        return spawned;
    }

    @Inject(method = "convertChest", remap = false, at = @At("RETURN"))
    private static void auram$converted(ItemStack input, UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue() == InteractionResult.CONSUME && context.getLevel() instanceof ServerLevel) {
            ArchiveProgress.converted(context.getPlayer());
        }
    }
}
