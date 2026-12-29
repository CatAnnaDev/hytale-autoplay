package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import org.joml.Vector3i;

public final class Tunnel {
    public interface Rock {
        double cost(int x, int y, int z);
    }

    private static final int MAX_EXPANSIONS = 12000;
    private static final int NEARBY_EXPANSIONS = 4000;
    private static final double EAGER = 12;
    private static final double BRICK_COST = 3;
    private static final double SLOPE_COST = 1.3;
    private static final int MAX_DROP = 3;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public record Reach(Vector3i target, List<PathFinder.Step> steps, double cost) {}

    private record Node(PathFinder.Step step, Node parent, double cost, double estimate, int bricks) {}

    private final Terrain terrain;
    private final Rock rock;
    private final int bricks;

    public Tunnel(Terrain terrain, Rock rock, int bricks) {
        this.terrain = terrain;
        this.rock = rock;
        this.bricks = bricks;
    }

    public List<PathFinder.Step> dig(PathFinder.Step start, Vector3i target) {
        return path(dig(start, step -> faces(step, target), step -> distance(step, target), EAGER,
            MAX_EXPANSIONS, Double.POSITIVE_INFINITY));
    }

    public List<PathFinder.Step> enter(PathFinder.Step start, Vector3i cell) {
        return path(dig(start, step -> step.x() == cell.x && step.z() == cell.z && step.y() <= cell.y
            && cell.y - step.y() <= 1, step -> distance(step, cell), EAGER, MAX_EXPANSIONS, Double.POSITIVE_INFINITY));
    }

    public Reach cheapest(PathFinder.Step start, List<Vector3i> targets, double most) {
        Long2ObjectOpenHashMap<Vector3i> posts = new Long2ObjectOpenHashMap<>(targets.size() * 5);
        for (Vector3i target : targets) {
            for (int[] side : SIDES) {
                posts.putIfAbsent(key(new PathFinder.Step(target.x + side[0], target.y - 1, target.z + side[1])), target);
            }
            posts.putIfAbsent(key(new PathFinder.Step(target.x, target.y - 2, target.z)), target);
        }
        Node end = dig(start, step -> posts.containsKey(key(step)), step -> 0, 0, NEARBY_EXPANSIONS, most);
        return end == null ? null : new Reach(posts.get(key(end.step)), trace(end), end.cost);
    }

    public List<PathFinder.Step> leave(PathFinder.Step start, int distance) {
        return path(dig(start, step -> Math.abs(step.x() - start.x()) + Math.abs(step.z() - start.z()) >= distance
            && terrain.standable(step.x(), step.y(), step.z()), step -> 0, 0, MAX_EXPANSIONS,
            Double.POSITIVE_INFINITY));
    }

    private Node dig(PathFinder.Step start, Predicate<PathFinder.Step> goal,
                     ToDoubleFunction<PathFinder.Step> estimate, double eagerness, int expanded, double most) {
        PriorityQueue<Node> open = new PriorityQueue<>((left, right) -> Double.compare(left.estimate, right.estimate));
        Long2DoubleOpenHashMap costs = new Long2DoubleOpenHashMap();
        costs.defaultReturnValue(Double.POSITIVE_INFINITY);
        open.add(new Node(start, null, 0, 0, bricks));
        for (int expansions = 0; expansions < expanded && !open.isEmpty(); expansions++) {
            Node current = open.poll();
            if (current.cost > costs.get(key(current.step))) {
                continue;
            }
            if (current.cost > most) {
                return null;
            }
            if (goal.test(current.step)) {
                return current;
            }
            for (int[] side : SIDES) {
                for (int climb = -1; climb <= 1; climb++) {
                    visit(current, new PathFinder.Step(current.step.x() + side[0], current.step.y() + climb,
                        current.step.z() + side[1]), open, costs, estimate, eagerness);
                }
                PathFinder.Step landing = landing(current.step, side);
                if (landing != null) {
                    visit(current, landing, open, costs, estimate, eagerness);
                }
            }
            visit(current, new PathFinder.Step(current.step.x(), current.step.y() + 1, current.step.z()),
                open, costs, estimate, eagerness);
        }
        return null;
    }

    private PathFinder.Step landing(PathFinder.Step from, int[] side) {
        int x = from.x() + side[0];
        int z = from.z() + side[1];
        for (int drop = 1; drop <= MAX_DROP; drop++) {
            if (!terrain.at(x, from.y() - drop, z).enterable()) {
                return null;
            }
            if (terrain.at(x, from.y() - drop - 1, z).solid()) {
                return drop == 1 ? null : new PathFinder.Step(x, from.y() - drop, z);
            }
        }
        return null;
    }

    private void visit(Node current, PathFinder.Step next, PriorityQueue<Node> open, Long2DoubleOpenHashMap costs,
                       ToDoubleFunction<PathFinder.Step> estimate, double eagerness) {
        boolean gap = rises(current.step, next) || !terrain.at(next.x(), next.y() - 1, next.z()).solid();
        if (gap && (current.bricks == 0 || !fillable(current.step, next))) {
            return;
        }
        double cost = current.cost + cost(current.step, next) + (gap ? BRICK_COST : 0);
        if (cost < costs.get(key(next))) {
            costs.put(key(next), cost);
            open.add(new Node(next, current, cost, cost + eagerness * estimate.applyAsDouble(next),
                current.bricks - (gap ? 1 : 0)));
        }
    }

    public static boolean rises(PathFinder.Step from, PathFinder.Step to) {
        return from.x() == to.x() && from.z() == to.z();
    }

    public static Vector3i floor(PathFinder.Step step) {
        return new Vector3i(step.x(), step.y() - 1, step.z());
    }

    public static boolean carries(PathFinder.Step origin, List<PathFinder.Step> steps, int from, int to, Vector3i cell) {
        for (int index = from - 1; index < to; index++) {
            if (floor(index < 0 ? origin : steps.get(index)).equals(cell)) {
                return true;
            }
        }
        return false;
    }

    public static List<Vector3i> openings(PathFinder.Step from, PathFinder.Step to) {
        if (rises(from, to)) {
            return List.of(new Vector3i(from.x(), from.y() + 2, from.z()));
        }
        List<Vector3i> cells = new ArrayList<>(3);
        if (to.y() > from.y()) {
            cells.add(new Vector3i(from.x(), from.y() + 2, from.z()));
        }
        for (int y = from.y() + 1; y > to.y() + 1; y--) {
            cells.add(new Vector3i(to.x(), y, to.z()));
        }
        cells.add(new Vector3i(to.x(), to.y() + 1, to.z()));
        cells.add(new Vector3i(to.x(), to.y(), to.z()));
        return cells;
    }

    private double cost(PathFinder.Step from, PathFinder.Step to) {
        if (terrain.at(to.x(), to.y() - 1, to.z()) == Terrain.Cell.TALL) {
            return Double.POSITIVE_INFINITY;
        }
        double total = to.y() == from.y() ? 1 : SLOPE_COST;
        for (Vector3i cell : openings(from, to)) {
            Terrain.Cell content = terrain.at(cell.x, cell.y, cell.z);
            if (content.enterable()) {
                continue;
            }
            if (!content.solid() || leaks(cell)) {
                return Double.POSITIVE_INFINITY;
            }
            total += rock.cost(cell.x, cell.y, cell.z);
        }
        return total;
    }

    private boolean fillable(PathFinder.Step from, PathFinder.Step to) {
        Vector3i floor = floor(to);
        Terrain.Cell cell = terrain.at(floor.x, floor.y, floor.z);
        return cell == Terrain.Cell.OPEN && (to.y() == from.y() || rises(from, to) || to.y() > from.y() && anchored(floor))
            || cell == Terrain.Cell.WATER && to.y() == from.y();
    }

    private boolean anchored(Vector3i cell) {
        for (int[] side : SIDES) {
            if (terrain.at(cell.x + side[0], cell.y, cell.z + side[1]).solid()) {
                return true;
            }
        }
        return terrain.at(cell.x, cell.y - 1, cell.z).solid();
    }

    private boolean leaks(Vector3i cell) {
        return fluid(cell.x + 1, cell.y, cell.z) || fluid(cell.x - 1, cell.y, cell.z)
            || fluid(cell.x, cell.y + 1, cell.z) || fluid(cell.x, cell.y, cell.z + 1)
            || fluid(cell.x, cell.y, cell.z - 1);
    }

    private boolean fluid(int x, int y, int z) {
        Terrain.Cell cell = terrain.at(x, y, z);
        return cell == Terrain.Cell.WATER || cell == Terrain.Cell.DANGER;
    }

    public static boolean faces(PathFinder.Step step, Vector3i target) {
        int sideways = Math.abs(step.x() - target.x) + Math.abs(step.z() - target.z);
        return sideways == 1 && target.y == step.y() + 1 || sideways == 0 && target.y == step.y() + 2;
    }

    private static double distance(PathFinder.Step step, Vector3i target) {
        return Math.max(Math.abs(step.x() - target.x) + Math.abs(step.z() - target.z), Math.abs(step.y() - target.y));
    }

    private static long key(PathFinder.Step step) {
        return (step.x() & 0x3FFFFFFL) << 38 | (step.z() & 0x3FFFFFFL) << 12 | step.y() & 0xFFFL;
    }

    private static List<PathFinder.Step> path(Node end) {
        return end == null ? null : trace(end);
    }

    private static List<PathFinder.Step> trace(Node end) {
        List<PathFinder.Step> steps = new ArrayList<>();
        for (Node node = end; node.parent != null; node = node.parent) {
            steps.add(node.step);
        }
        Collections.reverse(steps);
        return steps;
    }
}
