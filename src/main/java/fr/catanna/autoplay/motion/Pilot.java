package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Cover;
import fr.catanna.autoplay.world.Geography;
import fr.catanna.autoplay.world.Surveyor;
import fr.catanna.autoplay.world.Terrain;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3i;

final class Pilot {
    record Leg(PathFinder.Step goal, double beyond, boolean staged, int haste, Route ready) {
        static Leg last(PathFinder.Step goal) {
            return new Leg(goal, 0, false, 0, null);
        }

        double gap(PathFinder.Step step) {
            double height = goal.y() == PathFinder.ANY_HEIGHT ? 0 : goal.y() - step.y();
            return beyond + Math.hypot(Math.hypot(goal.x() - step.x(), goal.z() - step.z()), height);
        }
    }

    static final double HORIZON = 120;
    private static final double NEAR = 24;
    private static final double OPEN_COUNTRY = 60;
    private static final double STAGE = 90;
    private static final double TRAIL_STAGE = 40;
    private static final double TWISTED = 1.5;
    private static final double DIG_RATIO = 5;
    private static final double SPARE = 60;
    private static final double SAME_CAVE = 24;
    private static final int EXIT_EXPANSIONS = 60_000;
    private static final int SETTLING = 2;
    private static final double WET = 0.5;
    private static final double ARRIVED = 3;
    private static final int BEARINGS = 8;
    private static final double ASTERN = 0.4;

    private final Geography map;
    private volatile PathFinder.Step exit;
    private volatile PathFinder.Step sealed;

    Pilot(Geography map) {
        this.map = map;
    }

    void forget() {
        exit = null;
    }

    Leg plan(Terrain terrain, PathFinder.Step start, PathFinder.Step destination, boolean onFoot) {
        double distance = Math.hypot(destination.x() - start.x(), destination.z() - start.z());
        boolean exact = destination.y() != PathFinder.ANY_HEIGHT;
        double span = exact ? Math.hypot(distance, destination.y() - start.y()) : distance;
        if (span <= NEAR) {
            return Leg.last(destination);
        }
        if (!onFoot) {
            boolean deep = Cover.buried(terrain, start.x(), start.y(), start.z());
            boolean outdoors = !exact || distance > HORIZON
                || !Cover.buried(terrain, destination.x(), destination.y(), destination.z());
            Leg known = exact && (deep || !outdoors) ? trail(terrain, start, destination, DIG_RATIO * span + SPARE) : null;
            Leg leg = known != null || !deep || !outdoors ? known : ascend(terrain, start, destination, span);
            if (leg != null) {
                return leg;
            }
        }
        return overland(terrain, start, destination, distance);
    }

    private Leg trail(Terrain terrain, PathFinder.Step start, PathFinder.Step destination, double limit) {
        Trek trek = Trek.between(map.paths(), point(start), point(destination), limit);
        return trek == null ? null : trek.length() <= TRAIL_STAGE ? Leg.last(destination)
            : along(terrain, trek, start, destination);
    }

    private Leg ascend(Terrain terrain, PathFinder.Step start, PathFinder.Step destination, double span) {
        int surface = Surveyor.ground(terrain, start.x(), start.z());
        int depth = Math.max(0, surface - start.y());
        Trek trek = Trek.outside(map.paths(), point(start), DIG_RATIO * (depth + Math.min(span, HORIZON)) + SPARE);
        Leg leg = trek == null ? null : along(terrain, trek, start, destination);
        if (leg != null) {
            return leg;
        }
        if (exit != null && apart(exit, start) > ARRIVED) {
            return staged(exit, destination, null);
        }
        if (sealed == null || apart(sealed, start) > SAME_CAVE) {
            Route walk = new PathFinder(terrain).nearest(start,
                step -> !Cover.buried(terrain, step.x(), step.y(), step.z()), EXIT_EXPANSIONS);
            if (walk != null && walk.size() > 0) {
                exit = walk.end();
                return staged(exit, destination, walk);
            }
            sealed = start;
        }
        exit = shaft(terrain, start, destination, depth);
        return exit == null ? null : staged(exit, destination, null);
    }

    private static PathFinder.Step shaft(Terrain terrain, PathFinder.Step start, PathFinder.Step destination, int depth) {
        double heading = Math.atan2(destination.z() - start.z(), destination.x() - start.x());
        PathFinder.Step best = null;
        double least = Double.POSITIVE_INFINITY;
        for (int bearing = 0; bearing < BEARINGS; bearing++) {
            double turn = 2 * Math.PI * bearing / BEARINGS;
            PathFinder.Step top = settle(terrain, start.x() + (int) Math.round(Math.cos(heading + turn) * depth),
                start.z() + (int) Math.round(Math.sin(heading + turn) * depth));
            double cost = top.y() - start.y() + depth * ASTERN * (1 - Math.cos(turn));
            if (top.y() > start.y() && cost < least && !terrain.at(top.x(), top.y(), top.z()).equals(Terrain.Cell.WATER)) {
                least = cost;
                best = top;
            }
        }
        return best;
    }

    private Leg along(Terrain terrain, Trek trek, PathFinder.Step start, PathFinder.Step destination) {
        PathFinder.Step goal = null;
        PathFinder.Step before = start;
        double walked = 0;
        double reached = 0;
        for (Vector3i place : trek.places()) {
            PathFinder.Step step = new PathFinder.Step(place.x, place.y, place.z);
            walked += apart(before, step);
            before = step;
            if (walked > TRAIL_STAGE && goal != null) {
                break;
            }
            if (apart(start, step) > ARRIVED && terrain.standable(place.x, place.y, place.z)) {
                goal = step;
                reached = walked;
            }
        }
        if (goal == null) {
            return null;
        }
        Vector3i end = trek.places().getLast();
        return new Leg(goal, Math.max(0, trek.length() - reached)
            + Math.hypot(end.x - destination.x(), end.z - destination.z()), true, 0, null);
    }

    private Leg overland(Terrain terrain, PathFinder.Step start, PathFinder.Step destination, double distance) {
        if (distance <= OPEN_COUNTRY) {
            return Leg.last(destination);
        }
        Course.Way way = Course.plot(map.chart(), start.x(), start.z(), destination.x(), destination.z());
        if (way == null) {
            return distance <= HORIZON ? Leg.last(destination)
                : staged(settle(terrain, start.x() + (int) Math.round((destination.x() - start.x()) * STAGE / distance),
                    start.z() + (int) Math.round((destination.z() - start.z()) * STAGE / distance)), destination, null);
        }
        int haste = way.wet() > WET ? 1 : 0;
        if (distance <= HORIZON && way.cost() <= TWISTED * distance) {
            return new Leg(destination, 0, false, haste, null);
        }
        int index = 0;
        double walked = 0;
        while (index < way.xs().length - 1 && walked < STAGE) {
            index++;
            walked += Math.hypot(way.xs()[index] - way.xs()[index - 1], way.zs()[index] - way.zs()[index - 1]);
        }
        return index == way.xs().length - 1 ? new Leg(destination, 0, false, haste, null)
            : new Leg(settle(terrain, way.xs()[index], way.zs()[index]), way.cost() - way.costs()[index], true, haste, null);
    }

    static PathFinder.Step settle(Terrain terrain, int x, int z) {
        List<PathFinder.Step> places = new ArrayList<>();
        for (int column = x - SETTLING; column <= x + SETTLING; column++) {
            for (int row = z - SETTLING; row <= z + SETTLING; row++) {
                int y = Surveyor.ground(terrain, column, row);
                if (terrain.standable(column, y, row)) {
                    places.add(new PathFinder.Step(column, y, row));
                }
            }
        }
        places.sort(Comparator.comparingInt(PathFinder.Step::y));
        return places.isEmpty() ? new PathFinder.Step(x, PathFinder.ANY_HEIGHT, z) : places.get(places.size() / 2);
    }

    static Leg staged(PathFinder.Step goal, PathFinder.Step destination, Route ready) {
        return new Leg(goal, Math.hypot(goal.x() - destination.x(), goal.z() - destination.z()), true, 0, ready);
    }

    private static double apart(PathFinder.Step left, PathFinder.Step right) {
        return Math.hypot(Math.hypot(left.x() - right.x(), left.z() - right.z()), left.y() - right.y());
    }

    static Vector3dc point(PathFinder.Step step) {
        return new Vector3d(step.x() + 0.5, step.y(), step.z() + 0.5);
    }
}
