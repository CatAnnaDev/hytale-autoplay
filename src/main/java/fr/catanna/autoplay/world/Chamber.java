package fr.catanna.autoplay.world;

import java.util.List;
import org.joml.Vector3i;

public record Chamber(Vector3i bed, int dx, int dz) {
    public static final int UNFIT = -1;
    public static final int MOST_BRICKS = 20;
    private static final int LENGTH = 3;
    private static final int HEIGHT = 2;
    private static final int[][] WALLS = {
        {-1, 0, 0}, {-1, 0, 1},
        {0, 1, 0}, {0, 1, 1}, {0, -1, 0}, {0, -1, 1},
        {1, 1, 0}, {1, 1, 1}, {1, -1, 0}, {1, -1, 1},
        {2, 1, 0}, {2, 1, 1}, {2, -1, 0}, {2, -1, 1},
        {3, 0, 0}, {3, 0, 1}};
    private static final int[][] TURNS = {{0, 1}, {1, 0}, {0, -1}, {-1, 0}};
    private static final int[][] GATES = {{3, 0, 4, 0}, {2, 1, 2, 2}, {2, -1, 2, -2}};

    public static Chamber turned(Vector3i bed, int turn) {
        return new Chamber(new Vector3i(bed), TURNS[turn][0], TURNS[turn][1]);
    }

    public static Chamber snuggest(Terrain terrain, int x, int y, int z, int bricks) {
        Chamber best = null;
        int fewest = bricks + 1;
        for (int[] turn : TURNS) {
            Chamber chamber = behind(x, y, z, turn[0], turn[1]);
            int gaps = chamber.gaps(terrain);
            if (gaps != UNFIT && gaps < fewest) {
                fewest = gaps;
                best = chamber;
            }
        }
        return best;
    }

    public int turn() {
        return dz == 0 ? 2 - dx : 1 - dz;
    }

    public static Chamber behind(int x, int y, int z, int dx, int dz) {
        return new Chamber(new Vector3i(x - (LENGTH - 1) * dx, y, z - (LENGTH - 1) * dz), dx, dz);
    }

    public Vector3i foot() {
        return cell(1, 0, 0);
    }

    public Vector3i post() {
        return cell(LENGTH - 1, 0, 0);
    }

    public boolean holds(int x, int y, int z) {
        int along = (x - bed.x) * dx + (z - bed.z) * dz;
        int aside = (x - bed.x) * dz - (z - bed.z) * dx;
        return aside == 0 && along >= 0 && along < LENGTH && y >= bed.y && y < bed.y + HEIGHT;
    }

    public boolean sealed(Terrain terrain) {
        Vector3i post = post();
        return Enclosure.closed(terrain, post.x, post.y, post.z);
    }

    public int gaps(Terrain terrain) {
        for (int along = 0; along < LENGTH; along++) {
            if (at(terrain, along, 0, 0) != Terrain.Cell.OPEN || at(terrain, along, 0, 1) != Terrain.Cell.OPEN
                || at(terrain, along, 0, -1) != Terrain.Cell.SOLID) {
                return UNFIT;
            }
        }
        int gaps = 0;
        for (int[] wall : WALLS) {
            Terrain.Cell cell = at(terrain, wall[0], wall[1], wall[2]);
            if (cell.solid()) {
                continue;
            }
            if (cell != Terrain.Cell.OPEN || wall[2] == 0 && !at(terrain, wall[0], wall[1], -1).solid()) {
                return UNFIT;
            }
            gaps++;
        }
        boolean held = false;
        int roof = 0;
        for (int along = 0; along < LENGTH; along++) {
            Terrain.Cell cell = at(terrain, along, 0, HEIGHT);
            if (!cell.solid() && cell != Terrain.Cell.OPEN) {
                return UNFIT;
            }
            roof += cell.solid() ? 0 : 1;
            held |= cell.solid() || hangs(terrain, along);
        }
        if (roof == 0 || held) {
            return gaps + roof;
        }
        return ledge(terrain) == null ? UNFIT : gaps + roof + 1;
    }

    public Vector3i next(Terrain terrain) {
        for (int[] wall : WALLS) {
            if (!at(terrain, wall[0], wall[1], wall[2]).solid()) {
                return cell(wall[0], wall[1], wall[2]);
            }
        }
        boolean open = false;
        for (int along = 0; along < LENGTH; along++) {
            if (at(terrain, along, 0, HEIGHT).solid()) {
                continue;
            }
            if (hangs(terrain, along)) {
                return cell(along, 0, HEIGHT);
            }
            open = true;
        }
        return open ? ledge(terrain) : null;
    }

    public List<Vector3i> gate(Terrain terrain) {
        for (int[] gate : GATES) {
            if (at(terrain, gate[0], gate[1], 0).enterable() && at(terrain, gate[0], gate[1], 1).enterable()) {
                return List.of();
            }
        }
        for (int[] gate : GATES) {
            if (at(terrain, gate[2], gate[3], 0).enterable() && at(terrain, gate[2], gate[3], 1).enterable()) {
                return List.of(cell(gate[0], gate[1], 1), cell(gate[0], gate[1], 0));
            }
        }
        return List.of(cell(LENGTH, 0, 1), cell(LENGTH, 0, 0));
    }

    private Vector3i ledge(Terrain terrain) {
        for (int side = 1; side >= -1; side -= 2) {
            if (at(terrain, LENGTH - 1, side, HEIGHT) == Terrain.Cell.OPEN) {
                return cell(LENGTH - 1, side, HEIGHT);
            }
        }
        return null;
    }

    private boolean hangs(Terrain terrain, int along) {
        return at(terrain, along, 1, HEIGHT).solid() || at(terrain, along, -1, HEIGHT).solid()
            || at(terrain, along + 1, 0, HEIGHT).solid() || at(terrain, along - 1, 0, HEIGHT).solid()
            || at(terrain, along, 0, HEIGHT + 1).solid();
    }

    private Terrain.Cell at(Terrain terrain, int along, int aside, int height) {
        return terrain.at(bed.x + along * dx + aside * dz, bed.y + height, bed.z + along * dz - aside * dx);
    }

    private Vector3i cell(int along, int aside, int height) {
        return new Vector3i(bed.x + along * dx + aside * dz, bed.y + height, bed.z + along * dz - aside * dx);
    }
}
