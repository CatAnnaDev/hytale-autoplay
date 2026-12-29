package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import fr.catanna.autoplay.world.Terrain.Cell;
import org.joml.Vector3dc;

final class Brink {
    private static final int ABYSS = 8;
    private static final double SAMPLE = 0.5;
    private static final double WARY = 6;
    private static final double CLOSE = 2.5;
    private static final double CAREFUL_PACE = 0.5;
    private static final double CARRY_SECONDS = 0.35;
    private static final double STILL = 0.5;

    private final Terrain terrain;

    Brink(Terrain terrain) {
        this.terrain = terrain;
    }

    Motion temper(Motion motion, Vector3dc position, Vector3dc velocity, boolean settled) {
        if (!settled) {
            return overshoots(motion, position, velocity) ? motion.veering() : motion;
        }
        double edge = Math.min(edge(position, motion.dx(), motion.dz()), edge(position, velocity.x(), velocity.z()));
        if (edge > WARY) {
            return motion;
        }
        return motion.careful(motion.jump() || edge > CLOSE ? 1 : CAREFUL_PACE);
    }

    private double edge(Vector3dc position, double dx, double dz) {
        double length = Math.hypot(dx, dz);
        if (length < STILL) {
            return Double.POSITIVE_INFINITY;
        }
        for (double along = SAMPLE; along <= WARY; along += SAMPLE) {
            if (bottomless(position.x() + dx / length * along, position.y(), position.z() + dz / length * along)) {
                return along;
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    private boolean overshoots(Motion motion, Vector3dc position, Vector3dc velocity) {
        double carryX = velocity.x() * CARRY_SECONDS;
        double carryZ = velocity.z() * CARRY_SECONDS;
        return Math.hypot(motion.dx() - carryX, motion.dz() - carryZ) > Math.hypot(motion.dx(), motion.dz())
            && bottomless(position.x() + carryX, position.y(), position.z() + carryZ);
    }

    private boolean bottomless(double x, double y, double z) {
        int cellX = (int) Math.floor(x);
        int cellZ = (int) Math.floor(z);
        int top = (int) Math.floor(y + 0.2);
        for (int depth = 0; depth <= ABYSS; depth++) {
            Cell cell = terrain.at(cellX, top - depth, cellZ);
            if (cell.solid() || cell == Cell.WATER) {
                return false;
            }
        }
        return true;
    }
}
