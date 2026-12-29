package fr.catanna.autoplay.world;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3i;

public final class Cocoon {
    public static final int DEPTH = 3;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int HEIGHT = 2;

    private Cocoon() {}

    public static boolean sealed(Terrain terrain, int x, int y, int z) {
        return walled(terrain, x, y, z) && terrain.at(x, y - 1, z).solid() && terrain.at(x, y + HEIGHT, z).solid();
    }

    public static boolean walled(Terrain terrain, int x, int y, int z) {
        return enclosed(terrain, x, y, z) && enclosed(terrain, x, y + 1, z);
    }

    public static boolean pit(Terrain terrain, int x, int y, int z) {
        if (!terrain.standable(x, y, z)) {
            return false;
        }
        for (int depth = 1; depth <= DEPTH; depth++) {
            if (terrain.at(x, y - depth, z) != Terrain.Cell.SOLID || !enclosed(terrain, x, y - depth, z)) {
                return false;
            }
        }
        return terrain.at(x, y - DEPTH - 1, z) == Terrain.Cell.SOLID;
    }

    public static List<Vector3i> missing(Terrain terrain, int x, int y, int z) {
        if (!terrain.standable(x, y, z) || terrain.at(x, y, z) != Terrain.Cell.OPEN) {
            return null;
        }
        List<Vector3i> cells = new ArrayList<>();
        for (int[] side : SIDES) {
            int sideX = x + side[0];
            int sideZ = z + side[1];
            if (!terrain.at(sideX, y, sideZ).solid() && !terrain.at(sideX, y - 1, sideZ).solid()) {
                return null;
            }
            for (int height = 0; height < HEIGHT; height++) {
                if (!add(terrain, cells, sideX, y + height, sideZ)) {
                    return null;
                }
            }
        }
        if (terrain.at(x, y + HEIGHT, z).solid()) {
            return cells;
        }
        return hangs(terrain, x, y + HEIGHT, z) && add(terrain, cells, x, y + HEIGHT, z) ? cells : null;
    }

    private static boolean add(Terrain terrain, List<Vector3i> cells, int x, int y, int z) {
        Terrain.Cell cell = terrain.at(x, y, z);
        if (cell == Terrain.Cell.OPEN) {
            cells.add(new Vector3i(x, y, z));
            return true;
        }
        return cell.solid();
    }

    private static boolean enclosed(Terrain terrain, int x, int y, int z) {
        for (int[] side : SIDES) {
            if (!terrain.at(x + side[0], y, z + side[1]).solid()) {
                return false;
            }
        }
        return true;
    }

    private static boolean hangs(Terrain terrain, int x, int y, int z) {
        for (int[] side : SIDES) {
            if (terrain.at(x + side[0], y, z + side[1]).solid()) {
                return true;
            }
        }
        return terrain.at(x, y + 1, z).solid();
    }
}
