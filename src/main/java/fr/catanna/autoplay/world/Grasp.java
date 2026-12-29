package fr.catanna.autoplay.world;

import org.joml.Vector3d;
import org.joml.Vector3i;

public final class Grasp {
    public record Face(Vector3d point, Vector3i normal) {}

    public static final int[][] SIDES = {{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
    private static final double[][] SPOTS = {
        {0.5, 0.5}, {0.15, 0.15}, {0.85, 0.15}, {0.15, 0.85}, {0.85, 0.85}, {0.5, 0.1}, {0.5, 0.9}, {0.1, 0.5}, {0.9, 0.5},
        {0.05, 0.05}, {0.95, 0.05}, {0.05, 0.95}, {0.95, 0.95}, {0.3, 0.7}, {0.7, 0.3}, {0.3, 0.3}, {0.7, 0.7}};
    private static final double SKIN = 0.01;

    private Grasp() {}

    public static boolean touches(Terrain terrain, Vector3i cell) {
        for (int[] side : SIDES) {
            if (terrain.at(cell.x + side[0], cell.y + side[1], cell.z + side[2]).solid()) {
                return true;
            }
        }
        return false;
    }

    public static boolean near(double eyeX, double eyeY, double eyeZ, Vector3i cell, double reach) {
        return Vector3d.distanceSquared(eyeX, eyeY, eyeZ, cell.x + 0.5, cell.y + 0.5, cell.z + 0.5) <= reach * reach;
    }

    public static Face anchor(Terrain terrain, double eyeX, double eyeY, double eyeZ, Vector3i cell, double reach) {
        if (!near(eyeX, eyeY, eyeZ, cell, reach)) {
            return null;
        }
        for (int[] side : SIDES) {
            if (terrain.at(cell.x + side[0], cell.y + side[1], cell.z + side[2]).solid()) {
                Vector3d point = seen(terrain, eyeX, eyeY, eyeZ, cell, side, -1, reach);
                if (point != null) {
                    return new Face(point, new Vector3i(-side[0], -side[1], -side[2]));
                }
            }
        }
        return null;
    }

    public static Face surface(Terrain terrain, double eyeX, double eyeY, double eyeZ, Vector3i cell, double reach) {
        if (!near(eyeX, eyeY, eyeZ, cell, reach)) {
            return null;
        }
        for (int[] side : SIDES) {
            if (!terrain.at(cell.x + side[0], cell.y + side[1], cell.z + side[2]).solid()) {
                Vector3d point = seen(terrain, eyeX, eyeY, eyeZ, cell, side, 1, reach);
                if (point != null) {
                    return new Face(point, new Vector3i(side[0], side[1], side[2]));
                }
            }
        }
        return null;
    }

    private static Vector3d seen(Terrain terrain, double eyeX, double eyeY, double eyeZ, Vector3i cell, int[] side,
                                 int outward, double reach) {
        int axis = side[0] != 0 ? 0 : side[1] != 0 ? 1 : 2;
        double centerX = cell.x + 0.5 + side[0] * 0.5;
        double centerY = cell.y + 0.5 + side[1] * 0.5;
        double centerZ = cell.z + 0.5 + side[2] * 0.5;
        double facing = (eyeX - centerX) * side[0] + (eyeY - centerY) * side[1] + (eyeZ - centerZ) * side[2];
        if (facing * outward <= SKIN) {
            return null;
        }
        for (double[] spot : SPOTS) {
            double across = spot[0] - 0.5;
            double along = spot[1] - 0.5;
            double x = centerX + (axis == 0 ? side[0] * outward * SKIN : across);
            double y = centerY + (axis == 1 ? side[1] * outward * SKIN : axis == 0 ? across : along);
            double z = centerZ + (axis == 2 ? side[2] * outward * SKIN : along);
            if (Vector3d.distanceSquared(eyeX, eyeY, eyeZ, x, y, z) <= reach * reach
                && clear(terrain, eyeX, eyeY, eyeZ, x, y, z)) {
                return new Vector3d(x, y, z);
            }
        }
        return null;
    }

    static boolean clear(Terrain terrain, double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        int x = (int) Math.floor(fromX);
        int y = (int) Math.floor(fromY);
        int z = (int) Math.floor(fromZ);
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        double nextX = crossing(fromX, x, dx);
        double nextY = crossing(fromY, y, dy);
        double nextZ = crossing(fromZ, z, dz);
        while (true) {
            Terrain.Cell cell = terrain.at(x, y, z);
            if (cell.solid() || cell == Terrain.Cell.DOOR) {
                return false;
            }
            double nearest = Math.min(nextX, Math.min(nextY, nextZ));
            if (nearest >= 1) {
                return true;
            }
            if (nearest == nextX) {
                x += stepX;
                nextX += Math.abs(1 / dx);
            } else if (nearest == nextY) {
                y += stepY;
                nextY += Math.abs(1 / dy);
            } else {
                z += stepZ;
                nextZ += Math.abs(1 / dz);
            }
        }
    }

    private static double crossing(double from, int cell, double delta) {
        return delta == 0 ? Double.POSITIVE_INFINITY : ((delta > 0 ? cell + 1 : cell) - from) / delta;
    }
}
