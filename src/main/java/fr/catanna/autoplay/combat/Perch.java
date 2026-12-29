package fr.catanna.autoplay.combat;

import fr.catanna.autoplay.world.Terrain;
import org.joml.Vector3dc;

final class Perch {
    private static final int CLIMB = 3;

    private Perch() {}

    static boolean aloft(Terrain terrain, Vector3dc own, Vector3dc place) {
        int y = (int) Math.floor(place.y());
        if (y - own.y() < CLIMB) {
            return false;
        }
        for (int depth = 1; depth <= CLIMB; depth++) {
            if (terrain.at((int) Math.floor(place.x()), y - depth, (int) Math.floor(place.z())).solid()) {
                return false;
            }
        }
        return true;
    }
}
