package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public final class PathFinder {
    public record Step(int x, int y, int z) {}

    static final int NEARBY_EXPANSIONS = 8000;
    private static final int DISTANT_EXPANSIONS = 60_000;
    private static final int POLLING = 0x3FF;
    private static final double[] GREEDS = {1.15, 3, 12};
    private static final double GOAL_RADIUS = 1.5;
    private static final double EFFORT_SHARE = 0.05;
    private static final double WATER_COST = 1;
    private static final double DOOR_COST = 3;
    private static final double HAZARD_COST = 6;
    static final int ANY_HEIGHT = -1;
    private static final long SAME_TICK_NANOS = 30_000_000L;

    private final Glance terrain;
    private final Works works;
    private final Strides strides;
    private final Toil toil;
    private final Nodes nodes = new Nodes();
    private final Frontier open = new Frontier();
    private final Moves moves = this::relax;
    private int current;
    private double greed;
    private Step goal;
    private boolean guided;
    private int[] flooded = new int[1024];
    private int reached;
    private Step source;
    private long floodedAt;

    public PathFinder(Terrain terrain) {
        this(terrain, Works.NONE);
    }

    public PathFinder(Terrain terrain, Works works) {
        this.terrain = new Glance(terrain);
        this.works = works;
        strides = new Strides(this.terrain);
        toil = new Toil(this.terrain, works);
    }

    public List<Step> towards(int x, int y, int z, int targetX, int targetZ) {
        return towards(x, y, z, new Step(targetX, ANY_HEIGHT, targetZ));
    }

    public List<Step> towards(int x, int y, int z, Step target) {
        return route(new Step(x, y, z), target).steps();
    }

    public Route route(Step start, Step target) {
        return route(start, target, 0);
    }

    Route route(Step start, Step target, int haste) {
        Route best = null;
        for (int attempt = haste; attempt < GREEDS.length; attempt++) {
            Route found = attempt(start, target, attempt, () -> false);
            best = nearer(best, found);
            if (found.complete() || exhausted()) {
                break;
            }
        }
        return best;
    }

    static int attempts() {
        return GREEDS.length;
    }

    boolean exhausted() {
        return open.isEmpty();
    }

    Route nearer(Route best, Route found) {
        return found.complete() || best == null || distance(found.end()) < distance(best.end()) ? found : best;
    }

    Route attempt(Step start, Step target, int haste, BooleanSupplier abandoned) {
        goal = target;
        guided = true;
        greed = GREEDS[haste];
        source = null;
        begin(start.x, start.y, start.z);
        int best = 0;
        double bestScore = Double.POSITIVE_INFINITY;
        for (int expansions = 0; expansions < DISTANT_EXPANSIONS && !open.isEmpty(); expansions++) {
            if ((expansions & POLLING) == 0 && abandoned.getAsBoolean()) {
                break;
            }
            int node = settle();
            double remaining = distance(node);
            double score = remaining + nodes.costs[node] * EFFORT_SHARE;
            if (score < bestScore) {
                best = node;
                bestScore = score;
            }
            if (remaining <= GOAL_RADIUS) {
                return route(start, node, true);
            }
            expand(node);
        }
        return route(start, best, false);
    }

    private Route route(Step start, int end, boolean complete) {
        List<Step> path = nodes.trace(end);
        double[] spent = new double[path.size()];
        int node = end;
        for (int index = spent.length - 1; index >= 0; index--) {
            spent[index] = nodes.costs[node];
            node = nodes.parents[node];
        }
        return new Route(start, path, spent, complete);
    }

    public List<Step> nearest(int x, int y, int z, Predicate<Step> wanted) {
        Route found = nearest(new Step(x, y, z), wanted, NEARBY_EXPANSIONS);
        return found == null ? null : found.steps();
    }

    Route nearest(Step start, Predicate<Step> wanted, int budget) {
        long now = System.nanoTime();
        if (!start.equals(source) || now - floodedAt > SAME_TICK_NANOS) {
            guided = false;
            source = start;
            floodedAt = now;
            reached = 0;
            begin(start.x, start.y, start.z);
        }
        for (int index = 0; index < budget && (index < reached || !open.isEmpty()); index++) {
            if (index == reached) {
                flood();
            }
            if (wanted.test(step(flooded[index]))) {
                return route(start, flooded[index], true);
            }
        }
        return null;
    }

    public void renew() {
        source = null;
    }

    private void flood() {
        if (reached == flooded.length) {
            flooded = Arrays.copyOf(flooded, 2 * reached);
        }
        int node = settle();
        flooded[reached++] = node;
        expand(node);
    }

    private void begin(int x, int y, int z) {
        terrain.forget();
        nodes.clear();
        open.clear();
        int start = node(x, y, z);
        nodes.costs[start] = 0;
        open.offer(start, 0);
    }

    private int settle() {
        int node = open.poll();
        nodes.closed[node] = true;
        return node;
    }

    private void expand(int node) {
        current = node;
        Step from = step(node);
        strides.expand(from, nodes.built[node], moves);
        if (guided) {
            boolean sinks = goal.y != ANY_HEIGHT && from.y > goal.y;
            toil.expand(from, nodes.built[node], works.bricks() - nodes.bricks[node], sinks, moves);
        }
    }

    private void relax(int x, int y, int z, double cost, boolean paved) {
        int next = node(x, y, z);
        if (nodes.closed[next]) {
            return;
        }
        double total = nodes.costs[current] + cost + nodes.burdens[next];
        if (total < nodes.costs[next]) {
            nodes.costs[next] = total;
            nodes.parents[next] = current;
            nodes.built[next] = paved;
            nodes.bricks[next] = nodes.bricks[current] + (paved ? 1 : 0);
            open.offer(next, total + (guided ? distance(next) * greed : 0));
        }
    }

    private int node(int x, int y, int z) {
        int known = nodes.find(x, y, z);
        return known != Nodes.NOBODY ? known : nodes.add(x, y, z, burden(x, y, z));
    }

    private double burden(int x, int y, int z) {
        double burden = works.peril(x, y, z) + switch (terrain.at(x, y, z)) {
            case WATER -> WATER_COST;
            case DOOR -> DOOR_COST;
            default -> 0;
        };
        for (int side = 0; side < 4; side++) {
            int nearX = x + Strides.DIRECTIONS[side][0];
            int nearZ = z + Strides.DIRECTIONS[side][1];
            if (terrain.at(nearX, y, nearZ) == Cell.DANGER || terrain.at(nearX, y - 1, nearZ) == Cell.DANGER) {
                return burden + HAZARD_COST;
            }
        }
        return burden;
    }

    private Step step(int node) {
        return nodes.step(node);
    }

    private double distance(Step step) {
        return distance(step.x, step.y, step.z);
    }

    private double distance(int node) {
        return distance(nodes.x(node), nodes.y(node), nodes.z(node));
    }

    private double distance(int x, int y, int z) {
        int dx = Math.abs(goal.x - x);
        int dz = Math.abs(goal.z - z);
        double height = goal.y == ANY_HEIGHT ? 0 : Math.abs(goal.y - y);
        return Math.max(dx, dz) + (Strides.DIAGONAL - 1) * Math.min(dx, dz) + height;
    }
}
