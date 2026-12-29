package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3dc;

final class Shortcut {
    static final int LOOKAHEAD = 12;
    private static final int ONWARD = 40;
    private static final double REACH = 10;
    private static final double HALF_WIDTH = 0.35;
    private static final double ASLOPE = 0.6;
    private static final double CENTRED = 0.15;
    private static final int SAMPLES_PER_BLOCK = 3;

    private final Terrain terrain;

    Shortcut(Terrain terrain) {
        this.terrain = terrain;
    }

    int farthest(double x, double feet, double z, List<PathFinder.Step> path, int from) {
        int level = path.get(from).y();
        if (Math.abs(level - feet) > ASLOPE) {
            return from;
        }
        int best = from;
        int limit = Math.min(path.size() - 1, from + LOOKAHEAD);
        for (int candidate = from + 1; candidate <= limit; candidate++) {
            PathFinder.Step step = path.get(candidate);
            if (step.y() != level || !straight(x, z, step)) {
                break;
            }
            best = candidate;
        }
        return best;
    }

    int onward(Vector3dc position, List<PathFinder.Step> path, int from, int gate) {
        double x = position.x();
        double feet = position.y();
        double z = position.z();
        for (int candidate = Math.min(gate - 1, from + ONWARD); candidate > from; candidate--) {
            PathFinder.Step step = path.get(candidate);
            if (Math.abs(step.y() - feet) <= ASLOPE
                && Math.hypot(step.x() + 0.5 - x, step.z() + 0.5 - z) <= REACH && straight(x, z, step)) {
                return candidate;
            }
        }
        return from;
    }

    static double aside(Vector3dc position, Vector3dc hop, PathFinder.Step aim) {
        if (hop == null) {
            return Double.POSITIVE_INFINITY;
        }
        double dx = aim.x() + 0.5 - hop.x();
        double dz = aim.z() + 0.5 - hop.z();
        double share = Math.clamp(((position.x() - hop.x()) * dx + (position.z() - hop.z()) * dz)
            / Math.max(1e-6, dx * dx + dz * dz), 0, 1);
        return position.distance(hop.x() + share * dx, hop.y() + share * (aim.y() - hop.y()), hop.z() + share * dz);
    }

    static int closest(Vector3dc position, List<PathFinder.Step> path, int from, int limit) {
        int closest = from;
        double least = Double.POSITIVE_INFINITY;
        for (int candidate = from; candidate <= limit; candidate++) {
            PathFinder.Step step = path.get(candidate);
            double distance = Math.hypot(step.x() + 0.5 - position.x(), step.z() + 0.5 - position.z());
            if (distance < least) {
                closest = candidate;
                least = distance;
            }
        }
        return closest;
    }

    private boolean straight(double x, double z, PathFinder.Step end) {
        double dx = end.x() + 0.5 - x;
        double dz = end.z() + 0.5 - z;
        boolean centred = Math.min(Math.abs(dx), Math.abs(dz)) < CENTRED;
        int samples = (int) Math.ceil(SAMPLES_PER_BLOCK * Math.max(Math.abs(dx), Math.abs(dz)));
        for (int sample = 1; sample <= samples; sample++) {
            double centerX = x + dx * sample / samples;
            double centerZ = z + dz * sample / samples;
            for (int corner = 0; corner < 4; corner++) {
                int cellX = (int) Math.floor(centerX + ((corner & 1) == 0 ? -HALF_WIDTH : HALF_WIDTH));
                int cellZ = (int) Math.floor(centerZ + ((corner & 2) == 0 ? -HALF_WIDTH : HALF_WIDTH));
                if (terrain.at(cellX, end.y(), cellZ) != Terrain.Cell.OPEN
                    || !terrain.standable(cellX, end.y(), cellZ)
                    || !centred && terrain.tight(cellX, end.y(), cellZ)) {
                    return false;
                }
            }
        }
        return true;
    }
}
