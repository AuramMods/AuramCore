package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingAdaptations;
import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.entity.AquaFishingBobberEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AquaFishingBobberEntity.class)
abstract class AquacultureBobberMixin {
    @Shadow(remap = false) @Final private ItemStack fishingRod;

    @WrapOperation(method = "spawnLoot", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$landed(Level level, Entity entity, Operation<Boolean> original) {
        boolean accepted = original.call(level, entity);
        if (accepted && entity instanceof ItemEntity item)
            FishingProgress.caught((AquaFishingBobberEntity) (Object) this, item.getItem(), fishingRod);
        return accepted;
    }

    @ModifyExpressionValue(method = "catchingFish", at = {
            @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I"),
            @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I")
    })
    private int auram$biteWindow(int ticks) {
        var bobber = (AquaFishingBobberEntity) (Object) this;
        return ticks + FishingAdaptations.benefit(bobber.getPlayerOwner(), FishingAdaptations.Perk.FLOAT);
    }

    @WrapOperation(method = "retrieve", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$preserveBait(ItemStack bait, int damage, RandomSource random, ServerPlayer user,
                                       Operation<Boolean> original) {
        var angler = ((AquaFishingBobberEntity) (Object) this).getPlayerOwner();
        return FishingAdaptations.savesCharge(angler, FishingAdaptations.Perk.BAIT, damage, random)
                ? false : original.call(bait, damage, random, user);
    }

    @WrapOperation(method = "retrieve", at = @At(value = "INVOKE", ordinal = 1,
            target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void auram$preserveStackableBait(ItemStack bait, int count, Operation<Void> original) {
        var bobber = (AquaFishingBobberEntity) (Object) this;
        if (!FishingAdaptations.savesCharge(bobber.getPlayerOwner(), FishingAdaptations.Perk.BAIT, count, bobber.level().random))
            original.call(bait, count);
    }
}
