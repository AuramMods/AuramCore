package art.arcane.auram.mixin.aether;

import art.arcane.auram.Auram;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.aetherteam.aether.loot.modifiers.GlovesLootModifier", remap = false)
abstract class GloveLootRockSamplingMixin {
    @WrapOperation(method = "doApply(Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
            + "Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;",
            at = @At(value = "INVOKE", remap = true, target =
                    "Lnet/minecraft/server/level/ServerLevel;getBlockEntity(Lnet/minecraft/core/BlockPos;)"
                            + "Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity auram$skipSyntheticRockOrigin(ServerLevel level, BlockPos pos, Operation<BlockEntity> original) {
        // Rock recipe generation samples block drops without a real block at the loot origin.
        if (Auram.BYPASS_ROCK_GENERATION && pos.equals(BlockPos.ZERO)) return null;
        return original.call(level, pos);
    }
}
