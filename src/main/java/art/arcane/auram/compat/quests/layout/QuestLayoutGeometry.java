package art.arcane.auram.compat.quests.layout;

import art.arcane.auram.compat.quests.layout.QuestLayout.Node;
import art.arcane.auram.compat.quests.layout.QuestLayout.Position;

final class QuestLayoutGeometry {
    private static final double EPSILON = 1.0e-8;

    private QuestLayoutGeometry() {}

    static boolean crosses(Position a, Position b, Position c, Position d) {
        if (Math.max(a.x(), b.x()) < Math.min(c.x(), d.x()) || Math.max(c.x(), d.x()) < Math.min(a.x(), b.x())
                || Math.max(a.y(), b.y()) < Math.min(c.y(), d.y()) || Math.max(c.y(), d.y()) < Math.min(a.y(), b.y())) {
            return false;
        }
        // A shared endpoint, a touch, or authored collinear lines are not X-shaped crossings.
        return opposite(turn(a, b, c), turn(a, b, d)) && opposite(turn(c, d, a), turn(c, d, b));
    }

    private static double turn(Position a, Position b, Position point) {
        return (b.x() - a.x()) * (point.y() - a.y()) - (b.y() - a.y()) * (point.x() - a.x());
    }

    private static boolean opposite(double a, double b) {
        return a > EPSILON && b < -EPSILON || b > EPSILON && a < -EPSILON;
    }

    static boolean covers(Position a, Position b, Position point, Node node) {
        // Measure edge-to-node distance in the icon's elliptical footprint.
        double radiusX = node.width() * 0.5 + 0.1;
        double radiusY = node.height() * 0.5 + 0.1;
        double dx = (b.x() - a.x()) / radiusX;
        double dy = (b.y() - a.y()) / radiusY;
        double px = (point.x() - a.x()) / radiusX;
        double py = (point.y() - a.y()) / radiusY;
        double lengthSq = dx * dx + dy * dy;
        if (lengthSq <= EPSILON) return false;
        double t = (px * dx + py * dy) / lengthSq;
        if (t <= 0 || t >= 1) return false;
        double x = px - dx * t;
        double y = py - dy * t;
        return x * x + y * y < 1;
    }
}
