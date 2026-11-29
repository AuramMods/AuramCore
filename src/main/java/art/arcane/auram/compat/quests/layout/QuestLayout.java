package art.arcane.auram.compat.quests.layout;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.TreeSet;

/** Deterministic straight-line layout in FTB Quests' chapter coordinates. */
public final class QuestLayout {
    private static final int PARTIAL_ATTEMPTS = 5;
    private static final double CROSSING_COST = 100;
    private static final double TAU = 2 * StrictMath.PI;

    public record Position(double x, double y) {
        Position shift(double dx, double dy) {
            return new Position(x + dx, y + dy);
        }

        double distance(Position other) {
            return StrictMath.hypot(x - other.x, y - other.y);
        }
    }
    public record Node(long id, Position position, double width, double height) {}
    public record Dependency(long prerequisite, long quest) {}
    public enum Change { UNCHANGED, REPAIRED, REDRAWN }
    public record Result(Change change, Map<Long, Position> positions, int before, int after) {}

    public static Result solve(long chapterId, List<Node> nodes, List<Dependency> dependencies) {
        QuestLayout graph = new QuestLayout(nodes, dependencies);
        Position[] original = Arrays.stream(graph.nodes).map(Node::position).toArray(Position[]::new);
        boolean[] movable = new boolean[original.length];
        int before = graph.crossings(original, movable);
        if (before == 0) return new Result(Change.UNCHANGED, Map.of(), 0, 0);

        Position[] repaired = graph.repair(chapterId, original, movable);
        if (repaired != null) return graph.result(Change.REPAIRED, original, repaired, before, 0);

        Position[] redrawn = graph.redraw(chapterId);
        Arrays.fill(movable, false);
        int after = graph.crossings(redrawn, movable);
        if (after > 0) {
            // Normalize a best-effort redraw, so receiving it over FTB's sync cannot produce a second layout.
            repaired = graph.repair(chapterId, redrawn, movable);
            if (repaired != null) {
                redrawn = repaired;
                after = 0;
            }
        }
        return graph.result(Change.REDRAWN, original, redrawn, before, after);
    }

    record Edge(int from, int to) {
        boolean touches(int vertex) {
            return from == vertex || to == vertex;
        }

        int other(int vertex) {
            return from == vertex ? to : from;
        }
    }

    private final Node[] nodes;
    private final Edge[] edges;
    private final int[][] incident;

    private QuestLayout(List<Node> input, List<Dependency> dependencies) {
        nodes = input.stream().sorted(Comparator.comparingLong(Node::id)).toArray(Node[]::new);
        Map<Long, Integer> indices = new HashMap<>();
        for (int i = 0; i < nodes.length; i++) indices.put(nodes[i].id(), i);

        var sortedEdges = new TreeSet<>(Comparator.comparingInt(Edge::from).thenComparingInt(Edge::to));
        for (Dependency dependency : dependencies) {
            Integer from = indices.get(dependency.prerequisite());
            Integer to = indices.get(dependency.quest());
            if (from != null && to != null && !from.equals(to)) sortedEdges.add(new Edge(from, to));
        }
        edges = sortedEdges.toArray(Edge[]::new);
        List<List<Integer>> adjacency = new ArrayList<>(nodes.length);
        for (Node ignored : nodes) adjacency.add(new ArrayList<>());
        for (int i = 0; i < edges.length; i++) {
            adjacency.get(edges[i].from()).add(i);
            adjacency.get(edges[i].to()).add(i);
        }
        incident = adjacency.stream().map(list -> list.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
    }

    private Result result(Change change, Position[] original, Position[] positions, int before, int after) {
        Map<Long, Position> changes = new LinkedHashMap<>();
        for (int i = 0; i < nodes.length; i++) {
            if (!positions[i].equals(original[i])) changes.put(nodes[i].id(), positions[i]);
        }
        return new Result(change, Map.copyOf(changes), before, after);
    }

    private int crossings(Position[] points, boolean[] endpoints) {
        int count = 0;
        for (int i = 0; i < edges.length; i++) {
            Edge a = edges[i];
            for (int j = i + 1; j < edges.length; j++) {
                Edge b = edges[j];
                if (!intersects(a, b, points)) continue;
                count++;
                if (endpoints != null) {
                    endpoints[a.from()] = endpoints[a.to()] = true;
                    endpoints[b.from()] = endpoints[b.to()] = true;
                }
            }
        }
        return count;
    }

    private static boolean intersects(Edge a, Edge b, Position[] points) {
        return !a.touches(b.from()) && !a.touches(b.to())
                && QuestLayoutGeometry.crosses(points[a.from()], points[a.to()], points[b.from()], points[b.to()]);
    }

    private Position[] repair(long seed, Position[] original, boolean[] movable) {
        Position[] best = null;
        double bestTravel = Double.POSITIVE_INFINITY;
        for (int attempt = 0; attempt < PARTIAL_ATTEMPTS; attempt++) {
            Position[] candidate = original.clone();
            var random = new SplittableRandom(seedFor(seed, attempt));
            untangle(candidate, original, movable, 16, 1.1 + attempt * 0.45, random, true);
            if (crossings(candidate, null) != 0) continue;
            double travel = 0;
            for (int i = 0; i < candidate.length; i++) travel += original[i].distance(candidate[i]);
            if (travel < bestTravel) {
                best = candidate;
                bestTravel = travel;
            }
        }
        return best;
    }

    private void untangle(Position[] points, Position[] preferred, boolean[] movable, int rounds, double reach,
                          SplittableRandom random, boolean local) {
        int[] order = new int[nodes.length];
        int count = 0;
        for (int i = 0; i < nodes.length; i++) {
            if (movable[i] && incident[i].length != 0) order[count++] = i;
        }

        for (int round = 0; round < rounds; round++) {
            boolean[] crossed = new boolean[nodes.length];
            if (crossings(points, crossed) == 0) return;
            boolean improved = false;
            for (int i = count - 1; i >= 0; i--) {
                int swap = random.nextInt(i + 1);
                int vertex = order[swap];
                order[swap] = order[i];
                order[i] = vertex;
                if (!crossed[vertex]) continue;
                improved |= move(points, preferred[vertex], vertex, reach, random, local);
            }
            if (!improved && round >= 4) return;
        }
    }

    private boolean move(Position[] points, Position preferred, int node, double reach, SplittableRandom random,
                         boolean local) {
        Position start = points[node];
        Position best = start;
        double bestCost = moveCost(points, preferred, node);
        double averageLength = 0;
        for (int edge : incident[node]) averageLength += preferred.distance(points[edges[edge].other(node)]);
        averageLength /= incident[node].length;
        double step = Math.max(1.0, Math.min(8.0, averageLength * 0.32));
        double radius = reach * step;
        double phase = random.nextDouble(TAU);
        for (int i = 0; i < 20; i++) {
            double angle = phase + i * 2.399963229728653;
            double distance = radius * StrictMath.sqrt((i + 1) / 20.0);
            Position center = (i & 1) == 0 ? start : preferred;
            Position trial = center.shift(StrictMath.cos(angle) * distance, StrictMath.sin(angle) * distance);
            if ((local && trial.distance(preferred) > radius * 1.45) || !fits(points, node, trial)) continue;
            points[node] = trial;
            double cost = moveCost(points, preferred, node);
            if (cost + 1.0e-8 < bestCost) {
                best = trial;
                bestCost = cost;
            }
        }
        points[node] = best;
        return best != start;
    }

    private boolean fits(Position[] points, int node, Position trial) {
        for (int other = 0; other < points.length; other++) {
            if (other == node) continue;
            if (Math.abs(trial.x() - points[other].x()) < (nodes[node].width() + nodes[other].width()) * 0.5 + 0.18
                    && Math.abs(trial.y() - points[other].y()) < (nodes[node].height() + nodes[other].height()) * 0.5 + 0.18) {
                return false;
            }
        }
        return true;
    }

    private double moveCost(Position[] points, Position preferred, int vertex) {
        double cost = points[vertex].distance(preferred) * 0.65;
        for (int index : incident[vertex]) {
            Edge edge = edges[index];
            Position a = points[edge.from()];
            Position b = points[edge.to()];
            cost += a.distance(b) * 0.11;
            for (Edge other : edges) {
                if (intersects(edge, other, points)) cost += CROSSING_COST;
            }
            for (int i = 0; i < nodes.length; i++) {
                if (!edge.touches(i) && QuestLayoutGeometry.covers(a, b, points[i], nodes[i])) cost += 12;
            }
        }
        for (Edge edge : edges) {
            if (!edge.touches(vertex) && QuestLayoutGeometry.covers(points[edge.from()], points[edge.to()],
                    points[vertex], nodes[vertex])) cost += 12;
        }
        return cost;
    }

    private enum Style { STRAIGHT, SHIFT, WARP, SPIRAL }

    private Position[] redraw(long chapterId) {
        var chapterRandom = new SplittableRandom(seedFor(chapterId, -1));
        int direction = chapterRandom.nextInt(9);
        Style style = Style.values()[chapterRandom.nextInt(Style.values().length)];
        double bend = chapterRandom.nextBoolean() ? 1 : -1;
        double spacing = Arrays.stream(nodes).mapToDouble(n -> Math.max(n.width(), n.height())).max().orElse(1) + 1.7;
        Position[] best = null;
        int fewest = Integer.MAX_VALUE;
        boolean[] all = new boolean[nodes.length];
        Arrays.fill(all, true);

        for (int attempt = 0; attempt < 12; attempt++) {
            if (attempt == 3) {
                Position[] planar = PlanarQuestLayout.draw(nodes.length, edges, direction == 8);
                if (planar != null) {
                    for (double strength : new double[]{0.65, 0.3, 0.1, 0}) {
                        Position[] styled = orientPlanar(planar, spacing, direction, style, bend * strength);
                        if (crossings(styled, null) == 0) return styled;
                    }
                }
            }
            var random = new SplittableRandom(seedFor(chapterId, PARTIAL_ATTEMPTS + attempt));
            List<List<Integer>> layers = layers(random, attempt % 3);
            Position[] candidate = place(layers, spacing, direction, style, bend, attempt / 3);
            int crossingCount = crossings(candidate, null);
            if (crossingCount > 0) {
                untangle(candidate, candidate.clone(), all, 22, 2.2, random, false);
                crossingCount = crossings(candidate, null);
            }
            if (crossingCount < fewest) {
                fewest = crossingCount;
                best = candidate;
            }
            if (fewest == 0) break;
        }
        return best;
    }

    /** Longest prerequisite path gives depth. Neighbor sweeps bring related branches together within each row. */
    private List<List<Integer>> layers(SplittableRandom random, int sweepPattern) {
        int[] depth = new int[nodes.length];
        int[] incoming = new int[nodes.length];
        for (Edge edge : edges) incoming[edge.to()]++;
        var ready = new ArrayDeque<Integer>();
        for (int i = 0; i < nodes.length; i++) {
            if (incoming[i] == 0) ready.add(i);
        }
        while (!ready.isEmpty()) {
            int vertex = ready.remove();
            for (int index : incident[vertex]) {
                Edge edge = edges[index];
                if (edge.from() != vertex) continue;
                depth[edge.to()] = Math.max(depth[edge.to()], depth[vertex] + 1);
                if (--incoming[edge.to()] == 0) ready.add(edge.to());
            }
        }

        List<List<Integer>> layers = new ArrayList<>();
        double[] tie = new double[nodes.length];
        for (int vertex = 0; vertex < nodes.length; vertex++) {
            while (layers.size() <= depth[vertex]) layers.add(new ArrayList<>());
            layers.get(depth[vertex]).add(vertex);
            tie[vertex] = random.nextDouble();
        }
        for (List<Integer> layer : layers) layer.sort(Comparator.comparingDouble(vertex -> tie[vertex]));
        double[] slot = new double[nodes.length];
        double[] barycenter = new double[nodes.length];
        for (List<Integer> layer : layers) updateSlots(layer, slot);
        for (int sweep = 0; sweep < 12; sweep++) {
            boolean forward = (sweep + sweepPattern) % 2 == 0;
            for (int row = 0; row < layers.size(); row++) {
                List<Integer> layer = layers.get(forward ? row : layers.size() - 1 - row);
                for (int vertex : layer) {
                    double sum = 0;
                    double weight = 0;
                    for (int index : incident[vertex]) {
                        int other = edges[index].other(vertex);
                        int distance = depth[vertex] - depth[other];
                        if (distance == 0 || sweepPattern != 2 && ((distance > 0) != forward)) continue;
                        double influence = 1.0 / Math.abs(distance);
                        sum += slot[other] * influence;
                        weight += influence;
                    }
                    barycenter[vertex] = weight == 0 ? slot[vertex] : sum / weight;
                }
                layer.sort(Comparator.<Integer>comparingDouble(vertex -> barycenter[vertex])
                        .thenComparingDouble(vertex -> tie[vertex]));
                updateSlots(layer, slot);
            }
        }
        return layers;
    }

    private static void updateSlots(List<Integer> layer, double[] slots) {
        for (int i = 0; i < layer.size(); i++) slots[layer.get(i)] = i - (layer.size() - 1) * 0.5;
    }

    private Position[] place(List<List<Integer>> layers, double spacing, int direction, Style style, double bend,
                             int variation) {
        Position[] points = new Position[nodes.length];
        double heading = direction == 8 ? -TAU / 4 : direction * TAU / 8;
        double extent = spacing * Math.max(1, layers.size() - 1);
        double strength = 1 - variation * 0.24;
        double acrossScale = (variation % 2 == 0 ? 1.0 : 1.45) * spacing;
        boolean center = direction == 8;
        boolean singleRoot = center && layers.get(0).size() == 1;
        double ringSpacing = layers.stream().mapToDouble(row -> row.size() * spacing * 0.62).max().orElse(spacing);
        for (int depth = 0; depth < layers.size(); depth++) {
            List<Integer> layer = layers.get(depth);
            double t = depth * spacing / extent;
            for (int i = 0; i < layer.size(); i++) {
                double across = (i - (layer.size() - 1) * 0.5) * acrossScale;
                double along = depth * spacing * (variation % 2 == 0 ? 1.35 : 1.8);
                if (center) {
                    double radius = singleRoot && depth == 0 ? 0
                            : (depth + (singleRoot ? 0 : 1)) * spacing * 1.25 + ringSpacing;
                    double angle = heading + TAU * i / layer.size();
                    if (style == Style.SPIRAL) angle += t * bend * strength * 1.3;
                    if (style == Style.SHIFT) angle += StrictMath.sin(t * TAU * 0.5) * bend * strength * 0.4;
                    if (style == Style.WARP) radius *= 1 + 0.12 * strength * StrictMath.sin(angle * 2);
                    points[layer.get(i)] = new Position(radius * StrictMath.cos(angle), radius * StrictMath.sin(angle));
                    continue;
                }
                if (style == Style.SHIFT) across += StrictMath.sin(t * TAU * 0.5) * extent * 0.27 * strength * bend;
                if (style == Style.WARP) {
                    across *= 1 + t * strength * 0.65;
                    along *= 1 + t * strength * 0.28;
                }
                // Increasing the layer angle gives the progression a spiral-shaped sweep.
                double angle = heading + (style == Style.SPIRAL ? t * strength * 0.8 * bend : 0);
                points[layer.get(i)] = new Position(along * StrictMath.cos(angle) - across * StrictMath.sin(angle),
                        along * StrictMath.sin(angle) + across * StrictMath.cos(angle));
            }
        }
        fitIcons(points);
        return points;
    }

    private Position[] orientPlanar(Position[] grid, double spacing, int direction, Style style, double bend) {
        double extent = Arrays.stream(grid).mapToDouble(p -> Math.abs(p.x())).max().orElse(1);
        double heading = direction == 8 ? -TAU / 8 : direction * TAU / 8;
        Position[] points = new Position[grid.length];
        for (int i = 0; i < grid.length; i++) {
            double t = grid[i].x() / Math.max(1, extent);
            double along = grid[i].x();
            double across = grid[i].y();
            double angle = heading;
            switch (style) {
                case SHIFT -> across += StrictMath.sin(t * TAU * 0.5) * extent * bend * 0.25;
                case WARP -> {
                    along *= 1 + t * Math.abs(bend) * 0.3;
                    across *= 1 + t * Math.abs(bend) * 0.55;
                }
                case SPIRAL -> angle += t * bend * 0.8;
                case STRAIGHT -> { }
            }
            double unit = spacing * 0.7;
            points[i] = new Position(unit * (along * StrictMath.cos(angle) - across * StrictMath.sin(angle)),
                    unit * (along * StrictMath.sin(angle) + across * StrictMath.cos(angle)));
        }
        fitIcons(points);
        return points;
    }

    private void fitIcons(Position[] points) {
        // Scaling is affine and preserves intersections. Leave enough screen space even in a tightly curved layout.
        double scale = 1;
        for (int i = 0; i < points.length; i++) {
            for (int j = 0; j < i; j++) {
                double gapX = (nodes[i].width() + nodes[j].width()) * 0.5 + 0.4;
                double gapY = (nodes[i].height() + nodes[j].height()) * 0.5 + 0.4;
                double separation = Math.max(Math.abs(points[i].x() - points[j].x()) / gapX,
                        Math.abs(points[i].y() - points[j].y()) / gapY);
                if (separation > 0) scale = Math.max(scale, 1.0 / separation);
            }
        }
        if (scale > 1) {
            for (int i = 0; i < points.length; i++) points[i] = new Position(points[i].x() * scale, points[i].y() * scale);
        }
    }

    private static long seedFor(long chapterId, int attempt) {
        long seed = chapterId + 0x9E3779B97F4A7C15L * (attempt + 2L);
        seed = (seed ^ (seed >>> 30)) * 0xBF58476D1CE4E5B9L;
        seed = (seed ^ (seed >>> 27)) * 0x94D049BB133111EBL;
        return seed ^ (seed >>> 31);
    }
}
