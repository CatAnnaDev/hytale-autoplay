package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Terrain;

final class Threshold {
    private static final double REACHED = 0.6;
    private static final double CENTRED = 0.2;
    private static final double CAREFUL = 0.55;
    private static final float PATIENCE_SECONDS = 1;

    private Threshold() {}

    static double reach(Terrain terrain, PathFinder.Step step, float waiting) {
        return waiting < PATIENCE_SECONDS && terrain.tight(step.x(), step.y(), step.z()) ? CENTRED : REACHED;
    }

    static double pace(Terrain terrain, PathFinder.Step next) {
        return terrain.tight(next.x(), next.y(), next.z()) ? CAREFUL : 1;
    }
}
