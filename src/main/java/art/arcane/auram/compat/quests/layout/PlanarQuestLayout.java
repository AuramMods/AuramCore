package art.arcane.auram.compat.quests.layout;

import org.jgrapht.Graph;
import org.jgrapht.Graphs;
import org.jgrapht.alg.connectivity.ConnectivityInspector;
import org.jgrapht.alg.planar.BoyerMyrvoldPlanarityInspector;
import org.jgrapht.graph.DefaultEdge;
import org.jgrapht.graph.SimpleGraph;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static art.arcane.auram.compat.quests.layout.QuestLayout.Edge;
import static art.arcane.auram.compat.quests.layout.QuestLayout.Position;

/** Straight-line drawing of planar components using a triangulation and canonical grid order. */
final class PlanarQuestLayout {
    private PlanarQuestLayout() {}

    static Position[] draw(int size, Edge[] dependencies, boolean centered) {
        Graph<Integer, DefaultEdge> graph = new SimpleGraph<>(DefaultEdge.class);
        int[] incoming = new int[size];
        for (int i = 0; i < size; i++) graph.addVertex(i);
        for (Edge edge : dependencies) {
            graph.addEdge(edge.from(), edge.to());
            incoming[edge.to()]++;
        }
        List<List<Integer>> components = new ConnectivityInspector<>(graph).connectedSets().stream()
                .map(component -> component.stream().sorted().toList())
                .sorted(Comparator.<List<Integer>>comparingInt(List::size).reversed().thenComparingInt(list -> list.get(0)))
                .toList();

        Position[] chapter = new Position[size];
        double nextBand = 0;
        int centerRoot = -1;
        for (List<Integer> component : components) {
            int root = component.stream().min(Comparator.<Integer>comparingInt(v -> incoming[v])
                    .thenComparingInt(Integer::intValue)).orElseThrow();
            boolean primary = centered && centerRoot == -1;
            if (primary) centerRoot = root;
            List<Position> points = drawComponent(component, root, graph, primary);
            if (points == null) return null;

            double minY = points.stream().mapToDouble(Position::y).min().orElseThrow();
            double maxY = points.stream().mapToDouble(Position::y).max().orElseThrow();
            for (int i = 0; i < component.size(); i++) {
                chapter[component.get(i)] = points.get(i).shift(0, nextBand - minY);
            }
            nextBand += maxY - minY + 3;
        }
        if (centerRoot >= 0) {
            Position origin = chapter[centerRoot];
            for (int i = 0; i < size; i++) chapter[i] = chapter[i].shift(-origin.x(), -origin.y());
        }
        return chapter;
    }

    private static List<Position> drawComponent(List<Integer> vertices, int root, Graph<Integer, DefaultEdge> chapter,
                                                boolean centered) {
        int size = vertices.size();
        if (size == 1) return List.of(new Position(0, 0));
        int start = vertices.indexOf(root);
        if (size == 2) return start == 0 ? List.of(new Position(0, 0), new Position(2, 0))
                : List.of(new Position(2, 0), new Position(0, 0));

        Graph<Integer, DefaultEdge> graph = new SimpleGraph<>(DefaultEdge.class);
        for (int i = 0; i < size; i++) graph.addVertex(i);
        for (int i = 0; i < size; i++) {
            int vertex = vertices.get(i);
            for (int adjacent : Graphs.neighborListOf(chapter, vertex)) {
                int j = Collections.binarySearch(vertices, adjacent);
                if (j > i) graph.addEdge(i, j);
            }
        }

        int[][] rotation = triangulate(graph, size);
        if (rotation == null) return null;
        int end = rotation[start][0];
        int outer = previous(rotation[end], start);
        if (centered) {
            int[] face = faceAwayFrom(rotation, start);
            if (face != null) {
                start = face[0];
                end = face[1];
                outer = face[2];
            }
        }
        List<Placement> order = canonicalOrder(rotation, start, end, outer);
        if (order.size() != size - 2) return null;
        return grid(size, start, end, order);
    }

    private static int[] faceAwayFrom(int[][] rotation, int root) {
        for (int a = 0; a < rotation.length; a++) {
            if (a == root) continue;
            for (int b : rotation[a]) {
                int c = previous(rotation[b], a);
                if (b != root && c != root) return new int[]{a, b, c};
            }
        }
        return null;
    }

    /** Each chord joins vertices on the same face, preserving planarity. */
    private static int[][] triangulate(Graph<Integer, DefaultEdge> graph, int size) {
        while (true) {
            var inspector = new BoyerMyrvoldPlanarityInspector<>(graph);
            if (!inspector.isPlanar()) return null;
            var embedding = inspector.getEmbedding();
            int[][] rotation = new int[size][];
            for (int vertex = 0; vertex < size; vertex++) {
                int current = vertex;
                rotation[vertex] = embedding.getEdgesAround(vertex).stream()
                        .mapToInt(edge -> Graphs.getOppositeVertex(graph, edge, current)).toArray();
            }
            if (graph.edgeSet().size() == 3L * size - 6) return rotation;
            if (!insertFaceChord(graph, rotation)) return null;
        }
    }

    private static boolean insertFaceChord(Graph<Integer, DefaultEdge> graph, int[][] rotation) {
        Set<Long> visited = new HashSet<>();
        for (int start = 0; start < rotation.length; start++) {
            for (int next : rotation[start]) {
                int from = start;
                int to = next;
                List<Integer> face = new ArrayList<>();
                while (visited.add(((long) from << 32) | Integer.toUnsignedLong(to))) {
                    face.add(from);
                    int step = previous(rotation[to], from);
                    from = to;
                    to = step;
                }
                for (int span = 2; span <= face.size() / 2; span++) {
                    for (int i = 0; i < face.size(); i++) {
                        int a = face.get(i);
                        int b = face.get((i + span) % face.size());
                        if (a != b && !graph.containsEdge(a, b)) {
                            graph.addEdge(a, b);
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static int previous(int[] cycle, int vertex) {
        for (int i = 0; i < cycle.length; i++) {
            if (cycle[i] == vertex) return cycle[(i + cycle.length - 1) % cycle.length];
        }
        throw new IllegalStateException("A planar embedding returned a nonreciprocal edge");
    }

    private record Placement(int vertex, int left, int right) {}

    /** Remove chord-free vertices from the outer contour, then insert them in reverse. */
    private static List<Placement> canonicalOrder(int[][] rotation, int start, int end, int outside) {
        List<Integer> contour = new ArrayList<>(List.of(start, outside, end));
        List<Placement> order = new ArrayList<>(rotation.length - 2);
        BitSet onContour = new BitSet(rotation.length);
        contour.forEach(onContour::set);
        BitSet removed = new BitSet(rotation.length);
        for (int remaining = rotation.length; remaining > 2; remaining--) {
            int index = 1;
            for (; index < contour.size() - 1; index++) {
                int vertex = contour.get(index);
                int left = contour.get(index - 1);
                int right = contour.get(index + 1);
                boolean chord = false;
                for (int neighbor : rotation[vertex]) {
                    if (onContour.get(neighbor) && neighbor != left && neighbor != right) {
                        chord = true;
                        break;
                    }
                }
                if (!chord) break;
            }
            if (index == contour.size() - 1) return List.of();

            int vertex = contour.get(index);
            int left = contour.get(index - 1);
            int right = contour.get(index + 1);
            order.add(new Placement(vertex, left, right));
            var exposed = new ArrayList<Integer>();
            int next = previous(rotation[vertex], left);
            while (next != right) {
                if (!removed.get(next)) {
                    exposed.add(next);
                    onContour.set(next);
                }
                next = previous(rotation[vertex], next);
            }
            contour.remove(index);
            contour.addAll(index, exposed);
            onContour.clear(vertex);
            removed.set(vertex);
        }
        Collections.reverse(order);
        return order;
    }

    /** De Fraysseix–Pach–Pollack shifts reserve space on the exposed contour before inserting each vertex. */
    private static List<Position> grid(int size, int start, int end, List<Placement> order) {
        var contour = new ArrayList<>(List.of(start, end));
        int[] x = new int[size];
        int[] y = new int[size];
        BitSet[] following = new BitSet[size];
        for (int i = 0; i < size; i++) {
            following[i] = new BitSet(size);
            following[i].set(i);
        }
        for (Placement placement : order) {
            int vertex = placement.vertex();
            int left = placement.left();
            int right = placement.right();
            int leftIndex = contour.indexOf(left);
            int rightIndex = contour.indexOf(right);
            for (int i = leftIndex + 1; i < contour.size(); i++) {
                BitSet group = following[contour.get(i)];
                int shift = i >= rightIndex ? 2 : 1;
                for (int node = group.nextSetBit(0); node >= 0; node = group.nextSetBit(node + 1)) x[node] += shift;
                if (i < rightIndex) following[vertex].or(group);
            }
            x[vertex] = (x[left] + x[right] + y[right] - y[left]) / 2;
            y[vertex] = (x[right] - x[left] + y[left] + y[right]) / 2;
            contour.subList(leftIndex + 1, rightIndex).clear();
            contour.add(leftIndex + 1, vertex);
        }
        List<Position> points = new ArrayList<>(size);
        for (int i = 0; i < size; i++) points.add(new Position(x[i], y[i]));
        return points;
    }
}
