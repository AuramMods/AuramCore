package art.arcane.auram.mixin.felling;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.adda.enhanced_falling_trees.trees.DefaultTree", remap = false)
abstract class BrimwoodTreeMixin {
    @Unique
    private static final ResourceLocation AURAM_BRIMWOOD_LOG =
            ResourceLocation.fromNamespaceAndPath("regions_unexplored", "brimwood_log");
    @Unique
    private static final ResourceLocation AURAM_BRIMWOOD_MAGMA_LOG =
            ResourceLocation.fromNamespaceAndPath("regions_unexplored", "brimwood_log_magma");
    @Unique
    private static final ResourceLocation AURAM_BRIMWOOD_LEAVES =
            ResourceLocation.fromNamespaceAndPath("regions_unexplored", "brimwood_leaves");

    @Shadow
    public abstract boolean baseBlockCheck(BlockState state);

    @ModifyReturnValue(method = "isMatchingLog", at = @At("RETURN"), require = 1)
    private boolean auram$matchBrimwoodTrunk(boolean matches, BlockState candidate, BlockState origin) {
        return matches || (auram$isBrimwoodLog(origin) && auram$isBrimwoodLog(candidate) && baseBlockCheck(candidate));
    }

    @ModifyExpressionValue(method = "extraRequiredBlockCheck", at = @At(value = "INVOKE",
            target = "Ljava/lang/Boolean;booleanValue()Z"), require = 1)
    private boolean auram$acceptGeneratedBrimwoodLeaves(boolean persistent, BlockState state) {
        // The Brimwood worldgen features set PERSISTENT even for natural canopies.
        return persistent && !AURAM_BRIMWOOD_LEAVES.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    @Unique
    private static boolean auram$isBrimwoodLog(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return AURAM_BRIMWOOD_LOG.equals(id) || AURAM_BRIMWOOD_MAGMA_LOG.equals(id);
    }
}
