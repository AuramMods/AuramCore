package art.arcane.auram.mixin.occult;

import art.arcane.auram.compat.occultism.OccultAdaptations;
import art.arcane.auram.compat.occultism.OccultProgress;
import com.klikli_dev.occultism.common.entity.job.CrusherJob;
import com.klikli_dev.occultism.common.entity.spirit.SpiritEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

@Mixin(CrusherJob.class)
abstract class CrusherMixin {
    @Shadow(remap = false) protected Supplier<Float> crushingTimeMultiplier;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void auram$shortenWork(SpiritEntity spirit, Supplier<Float> speed, Supplier<Float> output,
                                   Supplier<Integer> tier, CallbackInfo ci) {
        Supplier<Float> nativeMultiplier = this.crushingTimeMultiplier;
        this.crushingTimeMultiplier = () -> {
            float duration = nativeMultiplier.get();
            if (!(spirit.getOwner() instanceof ServerPlayer player)) return duration;
            int reduction = OccultAdaptations.benefit(player, OccultAdaptations.Perk.CRUSHER);
            return reduction == 0 ? duration : duration * ((100 - reduction) / 100F);
        };
    }

    @WrapOperation(method = "update", at = @At(value = "INVOKE",
            target = "Lcom/klikli_dev/occultism/common/entity/spirit/SpiritEntity;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;",
            ordinal = 1))
    private ItemEntity auram$paidResult(SpiritEntity spirit, ItemStack result, Operation<ItemEntity> original) {
        ItemEntity dropped = original.call(spirit, result);
        if (dropped != null && !result.isEmpty() && spirit.getOwner() instanceof ServerPlayer player)
            OccultProgress.crushed(player);
        return dropped;
    }
}
