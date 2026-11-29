package art.arcane.auram.mixin.fishing;

import art.arcane.auram.compat.aquaculture.FishingProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teammetallurgy.aquaculture.entity.SpectralWaterArrowEntity;
import com.teammetallurgy.aquaculture.entity.WaterArrowEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BowItem.class)
abstract class WaterArrowMixin {
    @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean auram$launched(Level world, Entity arrow, Operation<Boolean> original,
                                   ItemStack bow, Level level, LivingEntity shooter, int timeLeft) {
        boolean accepted = original.call(world, arrow);
        if (accepted && shooter instanceof Player player && FishingProgress.is(bow, "neptunium_bow")
                && (arrow instanceof WaterArrowEntity || arrow instanceof SpectralWaterArrowEntity))
            FishingProgress.work(player, "deepwater/arrow", 10, "water_projectiles", 1, 12);
        return accepted;
    }
}
