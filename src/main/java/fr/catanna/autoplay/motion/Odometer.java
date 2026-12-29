package fr.catanna.autoplay.motion;

final class Odometer {
    private static final double CLOSER = 3;
    private static final int MAX_MISSES = 3;
    private static final int SPARE_STAGES = 8;
    private static final double STAGE_LENGTH = 20;
    private static final double SAME_STAGE = 16;

    private Pilot.Leg leg;
    private int stages;
    private double closest = Double.POSITIVE_INFINITY;
    private int misses;

    void reset() {
        leg = null;
        stages = 0;
        closest = Double.POSITIVE_INFINITY;
        misses = 0;
    }

    void retry() {
        misses = 0;
    }

    Pilot.Leg leg() {
        return leg;
    }

    boolean exhausted(Pilot.Leg next, PathFinder.Step origin) {
        boolean exhausted = false;
        if (leg == null) {
            stages = SPARE_STAGES + (int) (next.gap(origin) / STAGE_LENGTH);
        } else if (next.staged() && leg.gap(next.goal()) - leg.beyond() > SAME_STAGE) {
            exhausted = --stages < 0;
        }
        leg = next;
        return exhausted;
    }

    void progress(Route found) {
        closest = leg.gap(found.end());
        misses = 0;
    }

    boolean missed() {
        return ++misses >= MAX_MISSES;
    }

    boolean hopeless(Route found) {
        if (leg.gap(found.end()) <= closest - CLOSER) {
            progress(found);
            return false;
        }
        return missed() || found.size() == 0;
    }
}
