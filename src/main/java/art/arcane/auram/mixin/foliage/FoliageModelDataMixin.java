package art.arcane.auram.mixin.foliage;

import net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageSplit;
import net.karto.mc2.mc2_interactivefoliage.gpu.SnowRealMagicCompat;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.platform.forge.ForgeFoliageModel", remap = false)
abstract class FoliageModelDataMixin extends BakedModelWrapper<BakedModel> {
    @Shadow @Final private static ModelProperty<Boolean> LEFT_TO_GPU;
    @Shadow @Final private static ModelProperty<Boolean> ON_SNOW;

    // Mixin appends these initializers after the target creates the property keys.
    @Unique private static final ModelData auram$gpu = ModelData.builder().with(LEFT_TO_GPU, true).build();
    @Unique private static final ModelData auram$snow = ModelData.builder().with(ON_SNOW, true).build();

    private FoliageModelDataMixin(BakedModel original) {
        super(original);
    }

    /**
     * @author Auram
     * @reason Share immutable single-property data when the original branch derives from EMPTY.
     */
    @Override
    @Overwrite
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData input) {
        if (GpuFoliageSplit.isFoliageAt(level, pos, state) && GpuFoliageSplit.leaveToGpu(level, pos)) {
            return input == ModelData.EMPTY ? auram$gpu : input.derive().with(LEFT_TO_GPU, true).build();
        }
        ModelData base = super.getModelData(level, pos, state, input);
        if (!SnowRealMagicCompat.standsOnSnow(level, pos, state)) return base;
        return base == ModelData.EMPTY ? auram$snow : base.derive().with(ON_SNOW, true).build();
    }
}
