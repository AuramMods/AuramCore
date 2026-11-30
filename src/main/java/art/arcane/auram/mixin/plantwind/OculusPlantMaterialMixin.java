package art.arcane.auram.mixin.plantwind;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.irisshaders.iris.shaderpack.materialmap.BlockEntry;
import net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FungusBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = BlockMaterialMapping.class, remap = false)
abstract class OculusPlantMaterialMixin {
    @Inject(method = "createBlockStateIdMap", at = @At("RETURN"))
    private static void auram$addPlantMaterials(Int2ObjectMap<List<BlockEntry>> entries,
                                                CallbackInfoReturnable<Object2IntMap<BlockState>> result) {
        // The opt-in entry has no registered block, so Oculus leaves it out of the state map.
        List<BlockEntry> groundPlants = entries.get(54);
        NamespacedId marker = new NamespacedId("auram", "automatic_plant_wind");
        if (groundPlants == null || groundPlants.stream().noneMatch(entry -> entry.id().equals(marker))) {
            return;
        }

        Object2IntMap<BlockState> materials = result.getReturnValue();
        for (Block block : ForgeRegistries.BLOCKS) {
            if (!(block instanceof BushBlock) || block instanceof CropBlock || block instanceof StemBlock
                    || block instanceof AttachedStemBlock || block instanceof MushroomBlock
                    || block instanceof FungusBlock || block instanceof WaterlilyBlock) {
                continue;
            }

            ResourceLocation id = ForgeRegistries.BLOCKS.getKey(block);
            if (id == null || id.getNamespace().equals("minecraft")) {
                continue;
            }

            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (!state.canOcclude() && !state.blocksMotion() && state.getFluidState().isEmpty()) {
                    materials.putIfAbsent(state, auram$plantMaterial(block, state));
                }
            }
        }
    }

    @Unique
    private static int auram$plantMaterial(Block block, BlockState state) {
        // These IDs match AuramBliss's lib/blocks.glsl. Split tall plants at the block boundary.
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
            return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? 14 : 13;
        }
        if (block instanceof SaplingBlock) {
            return 15;
        }
        return block instanceof TallGrassBlock ? 12 : 54;
    }
}
