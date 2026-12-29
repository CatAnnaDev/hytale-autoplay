package fr.catanna.autoplay.world;

import org.joml.Vector3dc;

public interface Terrain {
    enum Cell {
        OPEN, SOLID, TALL, WATER, DANGER, DOOR;

        public boolean enterable() {
            return this == OPEN || this == DOOR;
        }

        public boolean solid() {
            return this == SOLID || this == TALL;
        }
    }

    double GRAZE = 0.15;

    Cell at(int x, int y, int z);

    default void admit(boolean gates) {}

    default boolean tight(int x, int y, int z) {
        return false;
    }

    default boolean strolls(double feet, int x, int y, int z, double dx, double dz) {
        return y - feet <= Treads.STEP;
    }

    default double surface(int x, int y, int z) {
        return y;
    }

    default double stance(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellY = footing(x, y, z);
        int cellZ = (int) Math.floor(z);
        return at(cellX, cellY - 1, cellZ).solid() ? Math.max(y, surface(cellX, cellY, cellZ)) : y;
    }

    default boolean ramp(int fromX, int fromY, int fromZ, int x, int y, int z) {
        return false;
    }

    default boolean standable(int x, int y, int z) {
        Cell feet = at(x, y, z);
        if (feet == Cell.WATER) {
            return at(x, y + 1, z) == Cell.OPEN;
        }
        return feet.enterable() && at(x, y + 1, z).enterable() && at(x, y - 1, z) == Cell.SOLID;
    }

    default int footing(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellY = (int) Math.floor(y + 0.2);
        int cellZ = (int) Math.floor(z);
        return at(cellX, cellY, cellZ).solid() && !at(cellX, cellY + 1, cellZ).solid() ? cellY + 1 : cellY;
    }

    default boolean visibleAround(double eyeX, double eyeY, double eyeZ, double margin, int x, int y, int z) {
        return visible(eyeX, eyeY, eyeZ, x, y, z)
            && visible(eyeX + margin, eyeY, eyeZ, x, y, z)
            && visible(eyeX - margin, eyeY, eyeZ, x, y, z)
            && visible(eyeX, eyeY, eyeZ + margin, x, y, z)
            && visible(eyeX, eyeY, eyeZ - margin, x, y, z);
    }

    default boolean visible(double eyeX, double eyeY, double eyeZ, int x, int y, int z) {
        return clear(eyeX, eyeY, eyeZ, x + 0.5, y + 0.5, z + 0.5, x, y, z);
    }

    default boolean flies(Vector3dc from, Vector3dc to) {
        return flies(from, to, 0) && flies(from, to, GRAZE);
    }

    private boolean flies(Vector3dc from, Vector3dc to, double lower) {
        return clear(from.x(), from.y() - lower, from.z(), to.x(), to.y() - lower, to.z(),
            (int) Math.floor(to.x()), (int) Math.floor(to.y()), (int) Math.floor(to.z()));
    }

    default boolean glimpsed(double eyeX, double eyeY, double eyeZ, int x, int y, int z) {
        return visible(eyeX, eyeY, eyeZ, x, y, z)
            || clear(eyeX, eyeY, eyeZ, x + (eyeX > x + 0.5 ? 0.95 : 0.05), y + 0.5, z + 0.5, x, y, z)
            || clear(eyeX, eyeY, eyeZ, x + 0.5, y + (eyeY > y + 0.5 ? 0.95 : 0.05), z + 0.5, x, y, z)
            || clear(eyeX, eyeY, eyeZ, x + 0.5, y + 0.5, z + (eyeZ > z + 0.5 ? 0.95 : 0.05), x, y, z);
    }

    private boolean clear(double eyeX, double eyeY, double eyeZ, double aimX, double aimY, double aimZ,
                          int x, int y, int z) {
        double dx = aimX - eyeX;
        double dy = aimY - eyeY;
        double dz = aimZ - eyeZ;
        int samples = (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 5);
        for (int sample = 1; sample < samples; sample++) {
            double progress = (double) sample / samples;
            int cellX = (int) Math.floor(eyeX + dx * progress);
            int cellY = (int) Math.floor(eyeY + dy * progress);
            int cellZ = (int) Math.floor(eyeZ + dz * progress);
            if (cellX == x && cellY == y && cellZ == z) {
                return true;
            }
            Cell cell = at(cellX, cellY, cellZ);
            if (cell.solid() || cell == Cell.DOOR) {
                return false;
            }
        }
        return true;
    }
}
