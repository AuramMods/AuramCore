package art.arcane.auram.mixin.arcane;

import art.arcane.auram.compat.arcane.ArcaneAdaptations;
import art.arcane.auram.compat.arcane.ArcaneProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stal111.forbidden_arcanus.common.item.BloodTestTubeItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BloodTestTubeItem.class, remap = false)
abstract class BloodCollectionMixin {
    @WrapOperation(method = "collectBlood", at = @At(value = "INVOKE",
            target = "Lcom/stal111/forbidden_arcanus/common/item/BloodTestTubeItem;setBlood(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack arcane$newTube(ItemStack stack, int blood, Operation<ItemStack> original,
                                            Player player, float damage) {
        ItemStack result = original.call(stack, arcane$scaledBlood(player, blood));
        if (BloodTestTubeItem.getBlood(result) > 0) arcane$collected(player);
        return result;
    }

    @WrapOperation(method = "collectBlood", at = @At(value = "INVOKE",
            target = "Lcom/stal111/forbidden_arcanus/common/item/BloodTestTubeItem;addBlood(Lnet/minecraft/world/item/ItemStack;I)V"))
    private static void arcane$fillTube(ItemStack stack, int blood, Operation<Void> original,
                                        Player player, float damage) {
        int before = BloodTestTubeItem.getBlood(stack);
        original.call(stack, arcane$scaledBlood(player, blood));
        if (BloodTestTubeItem.getBlood(stack) > before) arcane$collected(player);
    }

    @Unique
    private static int arcane$scaledBlood(Player player, int amount) {
        int bonus = ArcaneAdaptations.benefit(player, ArcaneAdaptations.Perk.BLOOD);
        if (bonus <= 0 || amount <= 0) return amount;
        return (int) Math.min(BloodTestTubeItem.MAX_BLOOD, amount + amount * (long) bonus / 100);
    }

    @Unique
    private static void arcane$collected(Player player) {
        ArcaneProgress.work(player, "blood/tube", 10, "blood", 1, 16);
    }
}
