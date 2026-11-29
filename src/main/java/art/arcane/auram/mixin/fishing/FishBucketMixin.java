package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.item.AquaFishBucket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AquaFishBucket.class)
abstract class FishBucketMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/MobSpawnType;ZZ)Lnet/minecraft/world/entity/Entity;"))
    private Entity auram$released(EntityType<?> type, ServerLevel level, ItemStack bucket, Player placer, BlockPos pos,
                                  MobSpawnType reason, boolean offset, boolean invert, Operation<Entity> original,
                                  Level originalLevel, Player angler, InteractionHand hand) {
        var fish = original.call(type, level, bucket, placer, pos, reason, offset, invert);
        if (fish != null && fish.isAddedToWorld()) FishingProgress.work(angler, "aquarium/release", 11, "aquarium", 2, 12);
        return fish;
    }
}
