package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingAdaptations;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.item.AquaFishingRodItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AquaFishingRodItem.class)
abstract class FishingRodMixin {
    @WrapOperation(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurt(ILnet/minecraft/util/RandomSource;Lnet/minecraft/server/level/ServerPlayer;)Z"))
    private boolean auram$protectRod(ItemStack rod, int damage, RandomSource random, ServerPlayer user,
                                    Operation<Boolean> original, Level level, Player angler, InteractionHand hand) {
        return FishingAdaptations.savesCharge(angler, FishingAdaptations.Perk.FERRULE, damage, random)
                ? false : original.call(rod, damage, random, user);
    }
}
