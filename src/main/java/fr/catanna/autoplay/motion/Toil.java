package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;

final class Toil {
    private static final double BRICK_COST = 5;
    private static final double SLOPE_COST = 2;

    private final Terrain terrain;
    private final Works works;

    Toil(Terrain terrain, Works works) {
        this.terrain = terrain;
        this.works = works;
    }

    void expand(PathFinder.Step from, boolean built, int bricks, boolean sinks, Moves moves) {
        if (works == Works.NONE) {
            return;
        }
        for (int side = 0; side < 4; side++) {
            int x = from.x() + Strides.DIRECTIONS[side][0];
            int z = from.z() + Strides.DIRECTIONS[side][1];
            if (!terrain.standable(x, from.y(), z)) {
                level(from, x, z, bricks, moves);
                up(from, x, z, bricks, moves);
            }
            if (sinks) {
                down(from, x, z, moves);
            }
        }
        if (bricks > 0 && terrain.at(from.x(), from.y(), from.z()) == Cell.OPEN
            && (built || terrain.at(from.x(), from.y() - 1, from.z()) == Cell.SOLID)) {
            offer(moves, from.x(), from.y() + 1, from.z(),
                SLOPE_COST + BRICK_COST + clearing(from.x(), from.y() + 2, from.z()), true);
        }
    }

    private void level(PathFinder.Step from, int x, int z, int bricks, Moves moves) {
        int y = from.y();
        Cell floor = terrain.at(x, y - 1, z);
        boolean gap = floor == Cell.OPEN || floor == Cell.WATER;
        if (gap ? bricks > 0 && terrain.at(x, y, z) != Cell.WATER : floor == Cell.SOLID) {
            offer(moves, x, y, z, 1 + (gap ? BRICK_COST : 0) + clearing(x, y + 1, z) + clearing(x, y, z), gap);
        }
    }

    private void up(PathFinder.Step from, int x, int z, int bricks, Moves moves) {
        int y = from.y() + 1;
        Cell floor = terrain.at(x, y - 1, z);
        boolean gap = floor == Cell.OPEN;
        if (gap ? bricks > 0 && anchored(x, y - 1, z) : floor == Cell.SOLID) {
            offer(moves, x, y, z, SLOPE_COST + (gap ? BRICK_COST : 0)
                + clearing(from.x(), y + 1, from.z()) + clearing(x, y + 1, z) + clearing(x, y, z), gap);
        }
    }

    private void down(PathFinder.Step from, int x, int z, Moves moves) {
        int y = from.y() - 1;
        if (terrain.at(x, y - 1, z) == Cell.SOLID) {
            offer(moves, x, y, z, SLOPE_COST
                + clearing(x, y + 2, z) + clearing(x, y + 1, z) + clearing(x, y, z), false);
        }
    }

    private static void offer(Moves moves, int x, int y, int z, double cost, boolean built) {
        if (cost < Works.IMPOSSIBLE) {
            moves.reach(x, y, z, cost, built);
        }
    }

    private double clearing(int x, int y, int z) {
        Cell cell = terrain.at(x, y, z);
        if (cell.enterable() || cell == Cell.WATER) {
            return 0;
        }
        return cell == Cell.DANGER || flooded(x, y, z) ? Works.IMPOSSIBLE : works.effort(x, y, z);
    }

    private boolean anchored(int x, int y, int z) {
        for (int side = 0; side < 4; side++) {
            if (terrain.at(x + Strides.DIRECTIONS[side][0], y, z + Strides.DIRECTIONS[side][1]).solid()) {
                return true;
            }
        }
        return terrain.at(x, y - 1, z).solid();
    }

    private boolean flooded(int x, int y, int z) {
        return fluid(x + 1, y, z) || fluid(x - 1, y, z) || fluid(x, y + 1, z) || fluid(x, y, z + 1) || fluid(x, y, z - 1);
    }

    private boolean fluid(int x, int y, int z) {
        Cell cell = terrain.at(x, y, z);
        return cell == Cell.WATER || cell == Cell.DANGER;
    }
}
