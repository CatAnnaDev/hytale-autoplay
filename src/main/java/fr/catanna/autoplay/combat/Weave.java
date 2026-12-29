package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector2d;
import org.joml.Vector3dc;

final class Weave {
    static final double STRIDE = 4.4;
    static final double DRAWN_SHARE = 0.667;
    static final double CLEARANCE = 0.75;

    private static final double ADVANCE = 0.8;
    private static final double HEAD_START = 0.25;

    private int side = 1;

    static boolean clears(Bite bite, double distance, double pace) {
        return bite.flies(distance) && bite.shot().blast() == 0
            && (distance / bite.shot().speed()) * pace >= CLEARANCE;
    }

    static boolean due(double seen, Bite bite, double distance) {
        return seen >= bite.shot().windup() - HEAD_START && seen < bite.shot().windup();
    }

    static Vector2d closing(Terrain terrain, Vector3dc own, Vector3dc target, Vector2d aside) {
        Vector2d way = new Vector2d(target.x() - own.x(), target.z() - own.z()).normalize(ADVANCE).add(aside).normalize();
        return Sidestep.room(terrain, own, way.x, way.y) > 1 ? way : aside;
    }

    Vector2d heading(Terrain terrain, Vector3dc own, Vector3dc shooter) {
        double dx = shooter.x() - own.x();
        double dz = shooter.z() - own.z();
        double length = Math.max(Math.hypot(dx, dz), 1e-6);
        double sideX = -dz / length;
        double sideZ = dx / length;
        for (int attempt = 0; attempt < 2; attempt++) {
            if (Sidestep.room(terrain, own, sideX * side, sideZ * side) > 1) {
                return new Vector2d(sideX * side, sideZ * side);
            }
            side = -side;
        }
        return null;
    }
}
