package fr.catanna.autoplay.motion;

import org.joml.Vector3dc;

final class Tether {
    record Rejoin(PathFinder.Step goal, Route tail) {}

    private static final int SHORTEST = 24;
    private static final double FARTHEST = 64;
    private static final double SLACK = 6;
    private static final double DETOUR = 1.15;
    private static final long MEMORY_NANOS = 180_000_000_000L;

    private Route kept;
    private long keptAt;

    void keep(Route route, int from) {
        if (route.origin() != null && route.size() - from > SHORTEST) {
            kept = route.tail(from);
            keptAt = System.nanoTime();
        }
    }

    void clear() {
        kept = null;
    }

    Rejoin take(Vector3dc position, PathFinder.Step destination) {
        Route route = kept;
        kept = null;
        if (route == null || System.nanoTime() - keptAt > MEMORY_NANOS
            || !passes(new PathFinder.Step((int) position.x(), (int) position.y(), (int) position.z()), route, destination)) {
            return null;
        }
        double nearest = Double.POSITIVE_INFINITY;
        for (PathFinder.Step step : route.steps()) {
            nearest = Math.min(nearest, apart(position, step));
        }
        if (nearest > FARTHEST) {
            return null;
        }
        int joint = route.size() - 1;
        while (apart(position, route.steps().get(joint)) > nearest + SLACK) {
            joint--;
        }
        return route.size() - joint > SHORTEST ? new Rejoin(route.steps().get(joint), route.tail(joint)) : null;
    }

    static boolean passes(PathFinder.Step here, Route route, PathFinder.Step goal) {
        return route.origin() != null
            && flat(here, route.end()) + flat(route.end(), goal) <= DETOUR * flat(here, goal) + SLACK;
    }

    private static double flat(PathFinder.Step from, PathFinder.Step to) {
        return Math.hypot(to.x() - from.x(), to.z() - from.z());
    }

    private static double apart(Vector3dc position, PathFinder.Step step) {
        return position.distance(step.x() + 0.5, step.y(), step.z() + 0.5);
    }
}
