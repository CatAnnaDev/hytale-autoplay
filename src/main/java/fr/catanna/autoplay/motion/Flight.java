package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3dc;

final class Flight {
    static final double GRAVITY = 32;
    private static final double CLEARANCE = 0.4;
    private static final double STEP = 0.3;
    private static final double KEPT = 0.92;
    private static final double GRIP = 1;
    private static final double SHORTEST = 0.08;

    private static final double CLOSE_RANGE = 1.45;
    private static final double FARTHEST_RANGE = 2.3;
    private static final double CONTACT = 0.85;
    private static final double NOTICE_SECONDS = 0.2;
    private static final double SAME_LEVEL = 0.3;
    private static final double SINGLE = 1.1;
    private static final double ASIDE = 0.6;
    private static final int RUNWAY_STEPS = 5;

    private Flight() {}

    static double range(Terrain terrain, Vector3dc position, PathFinder.Step next, double speed) {
        int x = (int) Math.floor(position.x());
        int y = (int) Math.floor(position.y() + 0.2);
        int z = (int) Math.floor(position.z());
        return next.y() - position.y() <= SINGLE && roomy(terrain, x, y, z)
            ? Math.clamp(CONTACT + speed * NOTICE_SECONDS, CLOSE_RANGE, FARTHEST_RANGE) : CLOSE_RANGE;
    }

    static int hurdle(Terrain terrain, List<PathFinder.Step> path, int index, int gate, Vector3dc position,
                      double speed) {
        if (index + 1 >= gate) {
            return index;
        }
        PathFinder.Step here = path.get(index);
        PathFinder.Step next = path.get(index + 1);
        double dx = next.x() + 0.5 - position.x();
        double dz = next.z() + 0.5 - position.z();
        double gap = Math.hypot(dx, dz);
        double aside = Math.abs((here.x() + 0.5 - position.x()) * dz - (here.z() + 0.5 - position.z()) * dx)
            / Math.max(gap, 1e-6);
        return next.y() == here.y() + 1 && Math.abs(here.y() - position.y()) < SAME_LEVEL && aside < SAME_LEVEL
            && roomy(terrain, here.x(), here.y(), here.z())
            && !terrain.ramp(here.x(), here.y(), here.z(), next.x(), next.y(), next.z())
            && gap < range(terrain, position, next, speed) ? index + 1 : index;
    }

    private static boolean roomy(Terrain terrain, int x, int y, int z) {
        return terrain.at(x, y + 2, z) == Terrain.Cell.OPEN && terrain.at(x, y + 3, z) == Terrain.Cell.OPEN;
    }

    static double height(Terrain terrain, Vector3dc position) {
        int x = (int) Math.floor(position.x());
        int z = (int) Math.floor(position.z());
        int feet = terrain.footing(position.x(), position.y(), position.z());
        for (int cell = feet; cell >= feet - 1; cell--) {
            if (terrain.at(x, cell - 1, z).solid()) {
                return position.y() - terrain.surface(x, cell, z);
            }
        }
        return Double.POSITIVE_INFINITY;
    }

    static double runway(List<PathFinder.Step> path, int index, int gate, Vector3dc position) {
        PathFinder.Step next = path.get(index);
        double headingX = next.x() + 0.5 - position.x();
        double headingZ = next.z() + 0.5 - position.z();
        double length = Math.hypot(headingX, headingZ);
        double best = length;
        for (int candidate = index + 1; candidate < Math.min(gate, index + RUNWAY_STEPS); candidate++) {
            double dx = path.get(candidate).x() + 0.5 - position.x();
            double dz = path.get(candidate).z() + 0.5 - position.z();
            double along = (dx * headingX + dz * headingZ) / length;
            if (along <= best || Math.abs(dx * headingZ - dz * headingX) / length > ASIDE) {
                break;
            }
            best = along;
        }
        return best;
    }

    static double crest(List<PathFinder.Step> path, int index, int gate) {
        PathFinder.Step next = path.get(index);
        if (index + 1 >= gate) {
            return next.y();
        }
        PathFinder.Step after = path.get(index + 1);
        return after.y() == next.y() + 1 ? after.y() : next.y();
    }

    static double spring(double rise, double strongest) {
        return rise > STEP ? Math.min(strongest, Math.sqrt(2 * GRAVITY * (rise + CLEARANCE))) : strongest;
    }

    static double remaining(double climbing, double rise) {
        double reserve = climbing * climbing - 2 * GRAVITY * rise;
        return reserve < 0 ? 0 : (climbing + Math.sqrt(reserve)) / GRAVITY;
    }

    static Vector3d steer(Vector3dc velocity, double dx, double dz, double carry, double rise, double pace) {
        double distance = Math.max(Math.hypot(dx, dz), 1e-6);
        double top = Math.max(pace, Math.hypot(velocity.x(), velocity.z()));
        double left = remaining(velocity.y(), Double.isNaN(rise) ? 0 : rise);
        double wanted = left == 0 ? pace : Math.min(top, Math.max(distance, carry) / Math.max(left, SHORTEST));
        Vector3d change = new Vector3d(dx / distance * wanted - velocity.x() * KEPT, 0,
            dz / distance * wanted - velocity.z() * KEPT);
        double length = change.length();
        return length > GRIP ? change.mul(GRIP / length) : change;
    }
}
