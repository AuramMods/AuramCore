package art.arcane.auram.compat.oculus;

import de.odysseus.ithaka.digraph.Digraph;
import de.odysseus.ithaka.digraph.Digraphs;
import de.odysseus.ithaka.digraph.EdgeWeights;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSet;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSetPolicy;
import de.odysseus.ithaka.digraph.util.fas.FeedbackArcSetProvider;

import java.util.Collections;
import java.util.List;

/**
 * Oculus orders each transparency group by computing a feedback arc set and a topological sort. A group with one
 * layer and no edges can only come out as that layer, so for exactly that shape these return an empty feedback arc
 * set and the sole layer without running either algorithm. Self-loops and larger groups take the original calls.
 */
public final class TranslucencyOrder {
    private static final FeedbackArcSet<?>[] EMPTY = new FeedbackArcSet<?>[FeedbackArcSetPolicy.values().length];

    static {
        for (FeedbackArcSetPolicy policy : FeedbackArcSetPolicy.values()) EMPTY[policy.ordinal()] = FeedbackArcSet.empty(policy);
    }

    private TranslucencyOrder() {}

    static boolean edgelessSingleton(Digraph<?> graph) {
        return graph.getVertexCount() == 1 && graph.getEdgeCount() == 0;
    }

    /** {@code provider.getFeedbackArcSet(graph, weights, policy)}; the empty set needs no work for an edgeless singleton. */
    @SuppressWarnings("unchecked")
    public static <V> FeedbackArcSet<V> feedbackArcSet(FeedbackArcSetProvider provider, Digraph<V> graph,
                                                       EdgeWeights<? super V> weights, FeedbackArcSetPolicy policy) {
        if (policy != null && edgelessSingleton(graph)) return (FeedbackArcSet<V>) EMPTY[policy.ordinal()];
        return provider.getFeedbackArcSet(graph, weights, policy);
    }

    /** {@code Digraphs.toposort(graph, descending)}; an edgeless singleton sorts to its one vertex. */
    public static <V> List<V> toposort(Digraph<V> graph, boolean descending) {
        if (edgelessSingleton(graph)) return Collections.singletonList(graph.vertices().iterator().next());
        return Digraphs.toposort(graph, descending);
    }
}
