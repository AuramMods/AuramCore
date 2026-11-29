package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismFields;
import com.blakebr0.mysticalagriculture.block.MysticalCropBlock;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MysticalCropBlock.class)
abstract class ResourceSeedRollMixin {
    @WrapOperation(method = "getDrops", at = @At(value = "INVOKE", target = "Ljava/lang/Math;random()D", ordinal = 1, remap = false), require = 1)
    private double auram$personalSeedRoll(Operation<Double> original, BlockState state, LootParams.Builder loot) {
        return MysticismFields.secondSeedRoll((MysticalCropBlock) (Object) this, loot, original.call());
    }
}
