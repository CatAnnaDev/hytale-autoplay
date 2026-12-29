package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3dc;

final class Tread {
    static final double LIFT = 0.55;
    private static final double LOWEST = 0.1;
    private static final double HIGHEST = 1.05;
    private static final double LATE = 0.65;
    private static final double TOP = 1.1;
    private static final double FRONT = 0.35;
    private static final double BESIDE = 1.6;
    private static final float PATIENCE_SECONDS = 0.12f;

    private float pressed;

    boolean blocks(float delta, Motion motion) {
        pressed = !motion.jump() && motion.footing().kerb() > LOWEST && motion.footing().kerb() < HIGHEST ? pressed + delta : 0;
        if (pressed < PATIENCE_SECONDS) {
            return false;
        }
        pressed = 0;
        return true;
    }

    static boolean walls(double kerb) {
        return kerb > LATE && kerb < TOP;
    }

    static double feet(Terrain terrain, List<PathFinder.Step> path, int index, Vector3dc position) {
        if (index > 0) {
            PathFinder.Step last = path.get(index - 1);
            double level = terrain.surface(last.x(), last.y(), last.z());
            if (level > position.y() && level - position.y() < LATE
                && Math.hypot(last.x() + 0.5 - position.x(), last.z() + 0.5 - position.z()) < BESIDE) {
                return level;
            }
        }
        return terrain.stance(position.x(), position.y(), position.z());
    }

    static double kerb(Terrain terrain, Vector3dc position, double dx, double dz) {
        double length = Math.max(Math.hypot(dx, dz), 1e-6);
        double ahead = Math.min(FRONT, length);
        return terrain.stance(position.x() + dx / length * ahead, position.y(), position.z() + dz / length * ahead)
            - position.y();
    }
}
