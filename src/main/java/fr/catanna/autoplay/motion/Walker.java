package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import java.util.function.Predicate;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Walker {
    private static final double ARRIVED = 0.25;
    private static final double LANDED = 0.6;
    private static final double CLIMBING = 1.1;
    private static final double BRAKING = 1.5;
    private static final double SLOWEST = 0.25;
    private static final double GAZE_DROP = 0.35;
    private static final float STUCK_SECONDS = 2f;
    private static final float HALTED_SECONDS = 0.4f;
    private static final int SPRINT_STEPS = 5;
    private static final int SKIPPABLE = 6;
    private static final int CHECKED_STEPS = 5;
    private static final double STRAYED = 3;
    private static final double OVERSHOT = 1.8;
    private static final double LEAP_RANGE = 1.75;
    private static final double GRASP_RANGE = 1.05;
    private static final double FLIGHT = 2.9;
    private static final double SLOWEST_JUMP = 0.45;
    private static final int UNKNOWN = Integer.MIN_VALUE;
    private static final int FORESIGHT = 24;

    private final Terrain terrain;
    private final PathFinder pathFinder;
    private final Shortcut shortcut;
    private Route route = Route.EMPTY;
    private List<PathFinder.Step> path = List.of();
    private Passage obstacle = Passage.FREE;
    private int gate;
    private int index;
    private float sinceProgress;
    private int departure;
    private boolean cutting;
    private Vector3d hop;

    Walker(Terrain terrain) {
        this.terrain = terrain;
        pathFinder = new PathFinder(terrain);
        shortcut = new Shortcut(terrain);
    }

    boolean planNearest(Vector3dc position, Predicate<PathFinder.Step> goal) {
        Route found = pathFinder.nearest(cell(position), goal, PathFinder.NEARBY_EXPANSIONS);
        if (found == null) {
            return false;
        }
        follow(found);
        return true;
    }

    void center(Vector3dc position) {
        follow(List.of(cell(position)));
    }

    private PathFinder.Step cell(Vector3dc position) {
        return new PathFinder.Step(
            floor(position.x()), terrain.footing(position.x(), position.y(), position.z()), floor(position.z()));
    }

    List<PathFinder.Step> ahead(int count) {
        return path.subList(index, count > path.size() - index ? path.size() : index + count);
    }

    void follow(List<PathFinder.Step> steps) {
        follow(Route.plain(steps));
    }

    void follow(Route next) {
        index = 0;
        departure = UNKNOWN;
        adopt(next);
    }

    void splice(int at, Route tail) {
        adopt(route.splice(at, tail));
    }

    private void adopt(Route next) {
        route = next;
        path = next.steps();
        gate = path.size();
        obstacle = Passage.FREE;
        sinceProgress = 0;
        cutting = false;
        hop = null;
    }

    boolean leadsTo(PathFinder.Step goal) {
        if (path.size() - index < SKIPPABLE || !Tether.passes(path.get(index), route, goal)) {
            return false;
        }
        route = route.partial();
        return true;
    }

    Route route() {
        return route;
    }

    int index() {
        return index;
    }

    Passage survey() {
        gate = path.size();
        obstacle = Passage.FREE;
        for (int step = index; step < Math.min(path.size(), index + FORESIGHT); step++) {
            Passage passage = Passage.inspect(terrain, route.before(step), path.get(step));
            if (passage != Passage.FREE) {
                gate = step;
                obstacle = passage;
                break;
            }
        }
        sinceProgress = gated() ? 0 : sinceProgress;
        return obstacle;
    }

    Passage obstacle() {
        return obstacle;
    }

    int gate() {
        return gate;
    }

    boolean gated() {
        return obstacle != Passage.FREE && index >= gate;
    }

    boolean arrived() {
        return index >= path.size();
    }

    boolean stuck() {
        return !arrived() && sinceProgress > STUCK_SECONDS;
    }

    void stop() {
        follow(Route.EMPTY);
    }

    Motion step(float delta, Vector3dc position, double speed, Explorer explorer) {
        sinceProgress += delta;
        advance(position, explorer);
        if (index < gate && Buoyancy.apart(terrain, position, path.get(index)) > OVERSHOT) {
            resumes(position);
        }
        if (index >= gate) {
            return null;
        }
        if (departure == UNKNOWN) {
            departure = terrain.footing(position.x(), position.y(), position.z());
        }
        int ahead = shortcut.farthest(position.x(), position.y(), position.z(), path.subList(0, gate), index);
        cutting = ahead > index;
        int closest = Shortcut.closest(position, path, index, ahead);
        sinceProgress = closest > index ? 0 : sinceProgress;
        index = Flight.hurdle(terrain, path, closest, gate, position, speed);
        ahead = Math.max(ahead, index);
        PathFinder.Step next = path.get(index);
        PathFinder.Step aim = path.get(ahead);
        Vector3d view = Outlook.along(path, index, position);
        double dx = aim.x() + 0.5 - position.x();
        double dz = aim.z() + 0.5 - position.z();
        double gap = Math.hypot(next.x() + 0.5 - position.x(), next.z() + 0.5 - position.z());
        boolean climbing = !terrain.strolls(Tread.feet(terrain, path, index, position), next.x(), next.y(), next.z(),
            next.x() + 0.5 - position.x(), next.z() + 0.5 - position.z())
            && terrain.at(next.x(), next.y(), next.z()) != Terrain.Cell.WATER;
        boolean leaping = index > 0 && Math.abs(next.x() - path.get(index - 1).x())
            + Math.abs(next.z() - path.get(index - 1).z()) > 1 && !beside(path.get(index - 1), next);
        boolean scaling = next.y() - footing(position) > 1;
        double kerb = Tread.kerb(terrain, position, dx, dz);
        boolean jump = sinceProgress > HALTED_SECONDS && Tread.walls(kerb) || climbing && gap < (scaling ? GRASP_RANGE : Flight.range(terrain, position, next, speed)) || leaping && gap < LEAP_RANGE;
        double braking = index == gate - 1 ? Math.clamp(Math.hypot(dx, dz) / BRAKING, SLOWEST, 1) : Threshold.pace(terrain, next);
        double pace = !jump ? braking : scaling ? SLOWEST_JUMP : Math.clamp(Flight.runway(path, index, gate, position) / FLIGHT, SLOWEST_JUMP, 1);
        return new Motion(dx, dz, view.x, view.y - GAZE_DROP, view.z, jump,
            !scaling && !leaping && gate - index > SPRINT_STEPS && braking == 1, pace, scaling ? next.y() : Motion.NO_LEDGE,
            Buoyancy.rise(terrain, next, position.y()), false, new Footing(kerb,
                Flight.height(terrain, position), Flight.runway(path, index, gate, position),
                Flight.crest(path, index, gate) - position.y()));
    }

    private boolean resumes(Vector3dc position) {
        int onward = index >= gate ? index - 1 : shortcut.onward(position, path, index - 1, gate);
        sinceProgress = onward > index ? 0 : sinceProgress;
        hop = onward > index ? new Vector3d(position) : hop;
        index = Math.max(index, onward);
        return onward >= index;
    }

    private int footing(Vector3dc position) {
        if (index > 0) {
            int sole = floor(position.y() + 0.2);
            boolean wading = terrain.at(floor(position.x()), sole, floor(position.z())) == Terrain.Cell.WATER;
            return wading ? Math.min(sole, path.get(index - 1).y()) : path.get(index - 1).y();
        }
        return departure == UNKNOWN ? floor(position.y() + 0.2) : departure;
    }

    boolean broken() {
        for (PathFinder.Step step : ahead(CHECKED_STEPS)) {
            if (!terrain.standable(step.x(), step.y(), step.z())) {
                return true;
            }
        }
        return false;
    }

    boolean strayed(Vector3dc position) {
        double nearest = Double.POSITIVE_INFINITY;
        for (int candidate = index; candidate <= Math.min(path.size(), index + CHECKED_STEPS); candidate++) {
            PathFinder.Step step = route.before(candidate);
            nearest = step == null ? nearest : Math.min(nearest, Buoyancy.apart(terrain, position, step));
        }
        return !arrived() && !cutting && nearest > STRAYED && Shortcut.aside(position, hop, path.get(index)) > STRAYED && !resumes(position);
    }

    private static boolean beside(PathFinder.Step first, PathFinder.Step second) {
        return Math.max(Math.abs(first.x() - second.x()), Math.abs(first.z() - second.z())) <= 1;
    }

    private void advance(Vector3dc position, Explorer explorer) {
        for (int candidate = Math.min(gate - 1, index + SKIPPABLE); candidate >= index; candidate--) {
            PathFinder.Step step = path.get(candidate);
            boolean last = candidate == gate - 1;
            if (Math.hypot(step.x() + 0.5 - position.x(), step.z() + 0.5 - position.z())
                <= (last ? ARRIVED : Threshold.reach(terrain, step, sinceProgress))
                && Math.abs(step.y() - position.y()) <= (last ? LANDED : CLIMBING)) {
                explorer.visit(step.x(), step.z());
                index = candidate + 1;
                hop = null;
                sinceProgress = 0;
                return;
            }
        }
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
