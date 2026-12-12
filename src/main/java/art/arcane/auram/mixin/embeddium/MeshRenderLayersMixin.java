package art.arcane.auram.mixin.embeddium;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.client.ChunkRenderTypeSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Slice;

import java.util.Iterator;
import java.util.List;

@Pseudo
@Mixin(targets = "me.jellysquid.mods.sodium.client.render.chunk.compile.tasks.ChunkBuilderMeshingTask", remap = false)
abstract class MeshRenderLayersMixin {
    private static final String EXECUTE = "execute(Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildContext;"
            + "Lme/jellysquid/mods/sodium/client/util/task/CancellationToken;)Lme/jellysquid/mods/sodium/client/render/chunk/compile/ChunkBuildOutput;";
    private static final String ITERATOR = "Lnet/minecraftforge/client/ChunkRenderTypeSet;iterator()Ljava/util/Iterator;";
    private static final String UPDATE = "Lme/jellysquid/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderContext;"
            + "update(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;"
            + "Lnet/minecraft/client/resources/model/BakedModel;JLnet/minecraftforge/client/model/data/ModelData;Lnet/minecraft/client/renderer/RenderType;)V";

    @Redirect(method = EXECUTE, at = @At(value = "INVOKE", target = ITERATOR), require = 1, allow = 1)
    private Iterator<RenderType> auram$beginLayers(ChunkRenderTypeSet set,
            @Share("layers") LocalRef<List<RenderType>> layers, @Share("layerIndex") LocalIntRef index) {
        if (set.getClass() != ChunkRenderTypeSet.class) {
            layers.set(null);
            return set.iterator();
        }
        layers.set(set.asList());
        index.set(0);
        return null;
    }

    @Redirect(method = EXECUTE, slice = @Slice(from = @At(value = "INVOKE", target = ITERATOR),
            to = @At(value = "INVOKE", target = UPDATE)), at = @At(value = "INVOKE",
            target = "Ljava/util/Iterator;hasNext()Z"), require = 1, allow = 1)
    private boolean auram$hasLayer(Iterator<?> iterator, @Share("layers") LocalRef<List<RenderType>> layers,
            @Share("layerIndex") LocalIntRef index) {
        List<RenderType> list = layers.get();
        return list == null ? iterator.hasNext() : index.get() < list.size();
    }

    @Redirect(method = EXECUTE, slice = @Slice(from = @At(value = "INVOKE", target = ITERATOR),
            to = @At(value = "INVOKE", target = UPDATE)), at = @At(value = "INVOKE",
            target = "Ljava/util/Iterator;next()Ljava/lang/Object;"), require = 1, allow = 1)
    private Object auram$nextLayer(Iterator<?> iterator, @Share("layers") LocalRef<List<RenderType>> layers,
            @Share("layerIndex") LocalIntRef index) {
        List<RenderType> list = layers.get();
        if (list == null) return iterator.next();
        int current = index.get();
        index.set(current + 1);
        return list.get(current);
    }
}
