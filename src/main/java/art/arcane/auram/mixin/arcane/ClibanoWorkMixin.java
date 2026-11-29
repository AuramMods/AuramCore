package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneAdaptations;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ClibanoFireType;
import com.stal111.forbidden_arcanus.common.block.entity.clibano.ClibanoMainBlockEntity;
import com.stal111.forbidden_arcanus.common.recipe.ClibanoRecipe;
import net.minecraft.core.RegistryAccess;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClibanoMainBlockEntity.class, remap = false)
abstract class ClibanoWorkMixin {
    @Shadow private ClibanoFireType fireType;

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE",
            target = "Lcom/stal111/forbidden_arcanus/common/block/entity/clibano/ClibanoMainBlockEntity;getBurnDuration(Lnet/minecraft/world/item/ItemStack;)I"))
    private static int arcane$fuel(ClibanoMainBlockEntity clibano, ItemStack stack, Operation<Integer> original) {
        int duration = original.call(clibano, stack);
        if (duration <= 0) return duration;
        int bonus = ArcaneAdaptations.benefit(ArcaneProgress.owner(clibano), ArcaneAdaptations.Perk.FUEL);
        return (int) Math.min(Integer.MAX_VALUE, duration + duration * (long) bonus / 100);
    }

    @Inject(method = "finishRecipe", at = @At("RETURN"))
    private void arcane$combustion(RegistryAccess access, ClibanoRecipe recipe, RandomSource random, int slot, CallbackInfo ci) {
        var owner = ArcaneProgress.owner((ClibanoMainBlockEntity) (Object) this);
        if (owner == null || recipe.getResultItem(access).isEmpty()) return;
        ArcaneProgress.work(owner, "clibano/work", 11, "clibano", 0, 0);
        ArcaneProgress.work(owner, "clibano/fire/" + fireType.getSerializedName(), 9, "combustion", 1, 18);
    }
}
