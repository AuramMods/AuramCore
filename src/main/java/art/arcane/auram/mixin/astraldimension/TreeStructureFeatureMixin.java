package art.arcane.auram.mixin.astraldimension;

import art.arcane.auram.compat.astraldimension.TreeTemplatePlacement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Cancellable;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.mcreator.astraldimension.world.features.StructureFeature", remap = false)
public abstract class TreeStructureFeatureMixin {
    @ModifyExpressionValue(method = {"place", "m_142674_"}, at = @At(value = "INVOKE", target =
            "Lnet/mcreator/astraldimension/world/features/configurations/StructureFeatureConfiguration;structure()Lnet/minecraft/resources/ResourceLocation;"),
            require = 1)
    private ResourceLocation auram$identifyTree(ResourceLocation template, @Share("uprightTree") LocalBooleanRef tree) {
        tree.set(TreeTemplatePlacement.isUprightTree(template));
        return template;
    }

    @WrapOperation(method = {"place", "m_142674_"}, at = @At(value = "INVOKE", remap = true, target =
            "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;placeInWorld(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructurePlaceSettings;Lnet/minecraft/util/RandomSource;I)Z"),
            require = 1)
    private boolean auram$placeWholeTree(StructureTemplate template, ServerLevelAccessor level, BlockPos origin,
                                         BlockPos processorOrigin, StructurePlaceSettings settings, RandomSource random,
                                         int flags, Operation<Boolean> original, @Share("uprightTree") LocalBooleanRef tree,
                                         @Cancellable CallbackInfoReturnable<Boolean> result) {
        if (!tree.get() || !(level instanceof WorldGenRegion region)) {
            return original.call(template, level, origin, processorOrigin, settings, random, flags);
        }
        BlockPos centered = TreeTemplatePlacement.centerOnAnchor(origin, template.getBoundingBox(settings, BlockPos.ZERO));
        if (!TreeTemplatePlacement.fits(template.getBoundingBox(settings, centered),
                region.getMinBuildHeight(), region.getMaxBuildHeight(), region::ensureCanWrite)) {
            result.setReturnValue(false);
            return false;
        }
        return original.call(template, region, centered, processorOrigin.offset(centered.subtract(origin)),
                settings, random, flags);
    }
}
