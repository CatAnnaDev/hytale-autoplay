package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;

public final class Rehearsal {
    private static final long LIMIT_NANOS = 1_500_000_000L;
    private static final int GROUND = 64;
    private static final int SPACING = 7;
    private static final int LENGTH = 80;
    private static final Terrain PILLARS = (x, y, z) -> y < GROUND
        || y < GROUND + 3 && Math.floorMod(x, SPACING) == 0 && Math.floorMod(z, SPACING) != 0
        ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    private Rehearsal() {}

    public static void run(Runnable thought) {
        long start = System.nanoTime();
        PathFinder finder = new PathFinder(PILLARS);
        PathFinder.Step origin = new PathFinder.Step(1, GROUND, 1);
        while (System.nanoTime() - start < LIMIT_NANOS) {
            finder.nearest(origin.x(), origin.y(), origin.z(), step -> false);
            finder.route(origin, new PathFinder.Step(LENGTH, GROUND, LENGTH));
            thought.run();
        }
    }
}
