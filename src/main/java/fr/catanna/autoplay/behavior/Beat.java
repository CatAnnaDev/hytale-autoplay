package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3dc;

record Beat(int x, int y, int z) {
    static final int SURFACE = Integer.MIN_VALUE;
    private static final int GRID = 24;
    private static final int RADIUS = 72;

    interface Within {
        boolean test(double x, double z);
    }

    static List<Beat> around(Vector3dc center, Within grounds) {
        List<Beat> beats = new ArrayList<>();
        for (int dx = -RADIUS; dx <= RADIUS; dx += GRID) {
            for (int dz = -RADIUS; dz <= RADIUS; dz += GRID) {
                if (grounds.test(center.x() + dx, center.z() + dz)) {
                    beats.add(new Beat((int) Math.floor(center.x()) + dx, SURFACE, (int) Math.floor(center.z()) + dz));
                }
            }
        }
        return beats;
    }

    double away(Self self) {
        double flat = Math.hypot(x - self.position().x(), z - self.position().z());
        return y == SURFACE ? flat : Math.hypot(flat, y - self.position().y());
    }
}
