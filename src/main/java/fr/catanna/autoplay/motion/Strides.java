package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;

final class Strides {
    static final double DIAGONAL = Math.sqrt(2);
    static final int[][] DIRECTIONS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    static final int HARMLESS_DROP = 6;
    static final int ROLLED_DROP = 9;
    private static final double ROLL_COST = 3;
    private static final int MAX_DIVE = 12;
    private static final int MAX_LEDGE = 4;
    private static final double LEDGE_COST = 4;
    private static final double RAMP_COST = 1.1;
    private static final double CLIMB_COST = 2;
    private static final double DROP_COST = 0.4;
    private static final double LEAP_COST = 4;

    private final Terrain terrain;

    Strides(Terrain terrain) {
        this.terrain = terrain;
    }

    void expand(PathFinder.Step from, boolean built, Moves moves) {
        boolean headroom = terrain.at(from.x(), from.y() + 2, from.z()).enterable();
        boolean firm = built || terrain.at(from.x(), from.y() - 1, from.z()) == Cell.SOLID;
        boolean tight = terrain.tight(from.x(), from.y(), from.z());
        for (int[] direction : DIRECTIONS) {
            int x = from.x() + direction[0];
            int y = from.y();
            int z = from.z() + direction[1];
            if (direction[0] != 0 && direction[1] != 0) {
                if (!tight && clear(x, y, from.z()) && clear(from.x(), y, z) && terrain.standable(x, y, z)
                    && !terrain.tight(x, y, z)) {
                    moves.reach(x, y, z, DIAGONAL, false);
                }
            } else if (terrain.standable(x, y, z)) {
                moves.reach(x, y, z, 1, false);
            } else if (terrain.standable(x, y + 1, z)) {
                if (headroom) {
                    moves.reach(x, y + 1, z, terrain.ramp(from.x(), y, from.z(), x, y + 1, z) ? RAMP_COST : CLIMB_COST,
                        false);
                }
            } else if (!clear(x, y, z)) {
                if (firm) {
                    scale(from, x, z, moves);
                }
            } else {
                descend(x, y, z, moves);
                if (firm && headroom) {
                    leap(from, direction[0], direction[1], moves);
                }
            }
        }
    }

    private void scale(PathFinder.Step from, int x, int z, Moves moves) {
        if (!terrain.at(x, from.y() + 1, z).solid()) {
            return;
        }
        for (int rise = 2; rise <= MAX_LEDGE; rise++) {
            if (terrain.at(from.x(), from.y() + rise, from.z()) != Cell.OPEN
                || terrain.at(from.x(), from.y() + rise + 1, from.z()) != Cell.OPEN) {
                return;
            }
            if (terrain.standable(x, from.y() + rise, z)) {
                moves.reach(x, from.y() + rise, z, LEDGE_COST + rise * CLIMB_COST, false);
                return;
            }
            if (!terrain.at(x, from.y() + rise, z).solid()) {
                return;
            }
        }
    }

    private void descend(int x, int y, int z, Moves moves) {
        for (int drop = 1; drop <= MAX_DIVE; drop++) {
            Cell cell = terrain.at(x, y - drop, z);
            if (drop <= ROLLED_DROP ? terrain.standable(x, y - drop, z)
                : cell == Cell.WATER && terrain.at(x, y - drop - 1, z) == Cell.WATER) {
                moves.reach(x, y - drop, z, 1 + drop * DROP_COST + (drop > HARMLESS_DROP && cell != Cell.WATER ? ROLL_COST : 0), false);
                return;
            }
            if (cell != Cell.OPEN) {
                return;
            }
        }
    }

    private void leap(PathFinder.Step from, int dx, int dz, Moves moves) {
        int landingX = from.x() + 2 * dx;
        int landingZ = from.z() + 2 * dz;
        if (terrain.at(from.x() + dx, from.y() + 2, from.z() + dz) == Cell.OPEN
            && terrain.at(landingX, from.y() + 2, landingZ) == Cell.OPEN
            && terrain.standable(landingX, from.y(), landingZ)) {
            moves.reach(landingX, from.y(), landingZ, LEAP_COST, false);
        }
    }

    private boolean clear(int x, int y, int z) {
        return passable(terrain.at(x, y, z)) && passable(terrain.at(x, y + 1, z));
    }

    private static boolean passable(Cell cell) {
        return cell.enterable() || cell == Cell.WATER;
    }
}
