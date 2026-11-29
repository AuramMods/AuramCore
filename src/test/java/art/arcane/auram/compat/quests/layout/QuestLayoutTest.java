package art.arcane.auram.compat.quests.layout;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static art.arcane.auram.compat.quests.layout.QuestLayout.Change;
import static art.arcane.auram.compat.quests.layout.QuestLayout.Dependency;
import static art.arcane.auram.compat.quests.layout.QuestLayout.Edge;
import static art.arcane.auram.compat.quests.layout.QuestLayout.Node;
import static art.arcane.auram.compat.quests.layout.QuestLayout.Position;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class QuestLayoutTest {
    @Test
    public void preservesAuthoredBranchesAndCoincidentSegments() {
        var nodes = List.of(node(1, 0, 0), node(2, 4, 0), node(3, 6, 0), node(4, 1, 0), node(5, 4, -4));
        var edges = List.of(edge(1, 2), edge(4, 3), edge(2, 5));
        var result = QuestLayout.solve(667, nodes, edges);
        assertEquals(Change.UNCHANGED, result.change());
        assertTrue(result.positions().isEmpty());
    }

    @Test
    public void repairsOnlyTheCrossingEndpointsAndIgnoresInputOrder() {
        var nodes = List.of(node(1, -4, -3), node(2, 4, 3), node(3, -4, 3), node(4, 4, -3),
                node(5, -12, 1), node(6, -12, 6));
        var edges = List.of(edge(3, 4), edge(1, 2), edge(5, 6));
        var result = QuestLayout.solve(341, nodes, edges);
        assertEquals(Change.REPAIRED, result.change());
        assertEquals(1, result.before());
        assertEquals(0, result.after());
        assertTrue(result.positions().keySet().stream().allMatch(id -> id <= 4));

        var reversedNodes = new ArrayList<>(nodes);
        var reversedEdges = new ArrayList<>(edges);
        Collections.reverse(reversedNodes);
        Collections.reverse(reversedEdges);
        assertEquals(result, QuestLayout.solve(341, reversedNodes, reversedEdges));
        assertTrue(QuestLayout.solve(341, apply(nodes, result.positions()), edges).positions().isEmpty());
    }

    @Test
    public void drawsPlanarRegionsJoinedByBridgesWithoutCrossings() {
        Edge[] graph = {
                new Edge(0, 1), new Edge(0, 2), new Edge(0, 3), new Edge(1, 2), new Edge(1, 3), new Edge(2, 3),
                new Edge(3, 4), new Edge(4, 5), new Edge(5, 6), new Edge(6, 7), new Edge(7, 4),
                new Edge(8, 9)
        };
        for (boolean centered : List.of(false, true)) {
            Position[] points = PlanarQuestLayout.draw(11, graph, centered);
            assertNotNull(points);
            assertEquals(11, List.of(points).stream().distinct().count());
            assertEquals(0D, points[0].distance(new Position(0D, 0D)), 1.0e-8);
            var nodes = new ArrayList<Node>();
            for (int i = 0; i < points.length; i++) nodes.add(new Node(i, points[i], 1, 1));
            var dependencies = new ArrayList<Dependency>();
            for (Edge e : graph) dependencies.add(edge(e.from(), e.to()));
            assertEquals(Change.UNCHANGED, QuestLayout.solve(2, nodes, dependencies).change());
        }
    }

    @Test
    public void redrawsNonplanarChaptersWithoutDriftingAfterSync() {
        var nodes = List.of(node(1, 0, 0), node(2, 4, 0), node(3, 8, 0),
                node(4, 0, 6), node(5, 4, 6), node(6, 8, 6), node(7, 24, 24));
        var edges = new ArrayList<Dependency>();
        for (long from = 1; from <= 3; from++) {
            for (long to = 4; to <= 6; to++) edges.add(edge(from, to));
        }
        var result = QuestLayout.solve(8, nodes, edges);
        assertEquals(Change.REDRAWN, result.change());
        assertEquals(7, result.positions().size());
        assertTrue(result.after() > 0 && result.after() < result.before());
        var synced = QuestLayout.solve(8, apply(nodes, result.positions()), edges);
        assertEquals(result.after(), synced.after());
        assertTrue(synced.positions().isEmpty());
    }

    private static List<Node> apply(List<Node> nodes, Map<Long, Position> positions) {
        return nodes.stream().map(n -> new Node(n.id(), positions.getOrDefault(n.id(), n.position()),
                n.width(), n.height())).toList();
    }

    private static Dependency edge(long from, long to) {
        return new Dependency(from, to);
    }

    private static Node node(long id, double x, double y) {
        return new Node(id, new Position(x, y), 1, 1);
    }
}
