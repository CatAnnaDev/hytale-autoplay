package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Region;
import org.joml.Vector3dc;

record Site(Region region, Crew.Labor labor) implements Works {
    private static final double PERIL_RANGE = 8;
    private static final double PERIL_COST = 6;

    @Override
    public double effort(int x, int y, int z) {
        return labor.burdens(region.material(x, y + 1, z)) ? IMPOSSIBLE
            : labor.effort(region.material(x, y, z)) + labor.toll(x, y, z);
    }

    @Override
    public int bricks() {
        return labor.bricks();
    }

    @Override
    public double peril(int x, int y, int z) {
        double total = 0;
        for (Vector3dc place : labor.perils()) {
            double distance = place.distance(x + 0.5, y, z + 0.5);
            total += distance < PERIL_RANGE ? PERIL_COST * (1 - distance / PERIL_RANGE) : 0;
        }
        return total;
    }
}
