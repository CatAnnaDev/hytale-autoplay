package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Muster;

final class Curfew {
    private static final double SPEED = 3;
    private static final double MARGIN_SECONDS = 75;
    private static final double WOUNDED = 0.6;
    private static final double UNCHARTED = 120;

    private Curfew() {}

    static String call(double remaining, double distance, Muster muster, boolean robbed) {
        double way = Double.isNaN(distance) ? UNCHARTED : distance;
        if (remaining < MARGIN_SECONDS + way / SPEED) {
            return "le temps presse";
        }
        if (robbed) {
            return "une mort de trop";
        }
        if (muster.meals() == 0 && muster.vigor() < WOUNDED) {
            return "plus rien pour se soigner";
        }
        return muster.free() == 0 ? "sac plein" : null;
    }
}
