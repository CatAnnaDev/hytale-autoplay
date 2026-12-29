package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

public final class Outlet {
    private static final int RADIUS = 14;
    private static final double BODY = 0.35;
    private static final int[][] SIDES = {{0, 1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}};

    private Outlet() {}

    public static boolean breathes(Terrain terrain, PathFinder.Step cell) {
        return terrain.at(cell.x(), cell.y() + 1, cell.z()).enterable()
            && terrain.at(cell.x(), cell.y(), cell.z()) != Cell.DANGER;
    }

    public static boolean harmless(Terrain terrain, PathFinder.Step cell) {
        return terrain.standable(cell.x(), cell.y(), cell.z())
            && terrain.at(cell.x(), cell.y() - 1, cell.z()) != Cell.DANGER;
    }

    public static boolean clearOf(Terrain terrain, PathFinder.Step cell, int gap) {
        for (int x = cell.x() - gap; x <= cell.x() + gap; x++) {
            for (int z = cell.z() - gap; z <= cell.z() + gap; z++) {
                for (int y = cell.y() - 1; y <= cell.y() + 1; y++) {
                    if (terrain.at(x, y, z) == Cell.DANGER) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public static boolean scorched(Terrain terrain, double x, double y, double z) {
        for (int corner = 0; corner < 4; corner++) {
            int cellX = (int) Math.floor(x + ((corner & 1) == 0 ? BODY : -BODY));
            int cellZ = (int) Math.floor(z + ((corner & 2) == 0 ? BODY : -BODY));
            int cellY = (int) Math.floor(y);
            if (terrain.at(cellX, cellY, cellZ) == Cell.DANGER || terrain.at(cellX, cellY + 1, cellZ) == Cell.DANGER) {
                return true;
            }
        }
        return false;
    }

    public static PathFinder.Step next(Terrain terrain, PathFinder.Step start, Predicate<PathFinder.Step> goal) {
        Map<PathFinder.Step, PathFinder.Step> origins = new HashMap<>();
        ArrayDeque<PathFinder.Step> open = new ArrayDeque<>();
        origins.put(start, start);
        open.add(start);
        while (!open.isEmpty()) {
            PathFinder.Step current = open.poll();
            if (goal.test(current)) {
                return first(origins, start, current);
            }
            for (int[] side : SIDES) {
                PathFinder.Step near =
                    new PathFinder.Step(current.x() + side[0], current.y() + side[1], current.z() + side[2]);
                if (within(start, near) && !origins.containsKey(near) && passable(terrain, near)
                    && (side[1] <= 0 || lifts(terrain, current))) {
                    origins.put(near, current);
                    open.add(near);
                }
            }
        }
        return null;
    }

    private static PathFinder.Step first(Map<PathFinder.Step, PathFinder.Step> origins, PathFinder.Step start,
                                         PathFinder.Step end) {
        PathFinder.Step step = end;
        while (!origins.get(step).equals(start)) {
            step = origins.get(step);
        }
        return step;
    }

    private static boolean within(PathFinder.Step start, PathFinder.Step cell) {
        return Math.abs(cell.x() - start.x()) <= RADIUS && Math.abs(cell.y() - start.y()) <= RADIUS
            && Math.abs(cell.z() - start.z()) <= RADIUS;
    }

    private static boolean passable(Terrain terrain, PathFinder.Step cell) {
        return !terrain.at(cell.x(), cell.y(), cell.z()).solid()
            && !terrain.at(cell.x(), cell.y() + 1, cell.z()).solid();
    }

    private static boolean lifts(Terrain terrain, PathFinder.Step cell) {
        return !terrain.at(cell.x(), cell.y(), cell.z()).enterable()
            || !terrain.at(cell.x(), cell.y() - 1, cell.z()).enterable();
    }
}
