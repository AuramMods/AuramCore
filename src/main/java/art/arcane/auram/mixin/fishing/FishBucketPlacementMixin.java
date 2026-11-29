package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.item.AquaFishBucket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MobBucketItem.class)
abstract class FishBucketPlacementMixin {
    @Unique private Player auram$releasingFish;

    @WrapOperation(method = "checkExtraContent", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/MobBucketItem;spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/BlockPos;)V"))
    private void auram$placingBucket(MobBucketItem item, ServerLevel level, ItemStack stack, BlockPos pos,
                                      Operation<Void> original, Player player, Level originalLevel,
                                      ItemStack originalStack, BlockPos originalPos) {
        if (!(item instanceof AquaFishBucket)) {
            original.call(item, level, stack, pos);
            return;
        }
        var previous = auram$releasingFish;
        auram$releasingFish = player;
        try {
            original.call(item, level, stack, pos);
        } finally {
            auram$releasingFish = previous;
        }
    }

    @WrapOperation(method = "spawn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/MobSpawnType;ZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity auram$spawnedFromBucket(EntityType<?> type, ServerLevel level, ItemStack stack, Player placer,
                                            BlockPos pos, MobSpawnType reason, boolean offset, boolean invert,
                                            Operation<Entity> original) {
        var fish = original.call(type, level, stack, placer, pos, reason, offset, invert);
        if (auram$releasingFish != null && fish != null && fish.isAddedToWorld())
            FishingProgress.work(auram$releasingFish, "aquarium/release", 11, "aquarium", 2, 12);
        return fish;
    }
}
