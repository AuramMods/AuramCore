package art.arcane.auram.mixin.oculus;

import art.arcane.auram.compat.oculus.TranslucencyOrder;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.odysseus.ithaka.digraph.Digraph;
import de.odysseus.ithaka.digraph.EdgeWeights;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSet;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSetPolicy;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSetProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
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

    // A used graph with one layer and no edges orders to that layer; skip the feedback arc set and sort for it.
    @Redirect(method = "getRenderOrder", at = @At(value = "INVOKE",
            target = "Lde/odysseus/ithaka/digraph/util/fas/FeedbackArcSetProvider;getFeedbackArcSet(Lde/odysseus/ithaka/digraph/Digraph;Lde/odysseus/ithaka/digraph/EdgeWeights;Lde/odysseus/ithaka/digraph/util/fas/FeedbackArcSetPolicy;)Lde/odysseus/ithaka/digraph/util/fas/FeedbackArcSet;"))
    private <V> FeedbackArcSet<V> auram$feedbackArcSet(FeedbackArcSetProvider provider, Digraph<V> graph,
                                                       EdgeWeights<? super V> weights, FeedbackArcSetPolicy policy) {
        return TranslucencyOrder.feedbackArcSet(provider, graph, weights, policy);
    }

    @Redirect(method = "getRenderOrder", at = @At(value = "INVOKE",
            target = "Lde/odysseus/ithaka/digraph/Digraphs;toposort(Lde/odysseus/ithaka/digraph/Digraph;Z)Ljava/util/List;"))
    private <V> List<V> auram$toposort(Digraph<V> graph, boolean descending) {
        return TranslucencyOrder.toposort(graph, descending);
    }
}
