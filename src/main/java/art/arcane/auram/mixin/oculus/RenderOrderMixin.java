package art.arcane.auram.mixin.oculus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.odysseus.ithaka.digraph.Digraph;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Pseudo
@Mixin(targets = "net.irisshaders.batchedentityrendering.impl.ordering.GraphTranslucencyRenderOrderManager", remap = false)
abstract class RenderOrderMixin {
    // Empty transparency graphs produce no layers. Keep the original ordering algorithm for every used graph.
    @ModifyExpressionValue(method = "getRenderOrder", at = @At(value = "INVOKE",
            target = "Ljava/util/EnumMap;values()Ljava/util/Collection;", ordinal = 1))
    private Collection<Digraph<?>> auram$populatedLayers(Collection<Digraph<?>> graphs) {
        ArrayList<Digraph<?>> used = null;
        for (var graph : graphs) {
            if (graph.getVertexCount() == 0) continue;
            if (used == null) used = new ArrayList<>(graphs.size());
            used.add(graph);
        }
        return used == null ? List.of() : used;
    }
}
