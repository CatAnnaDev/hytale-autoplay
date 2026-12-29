package fr.catanna.autoplay.combat;

import java.util.Arrays;
import java.util.OptionalDouble;

final class Huddle {
    static final double RANGE = 4.5;

    private static final double SURROUNDED = Math.toRadians(150);
    private static final float BREAKOUT_SECONDS = 0.5f;
    private static final float REST_SECONDS = 1.5f;

    private float leaving;
    private float resting;
    private double heading;

    OptionalDouble leave(float delta, double[] bearings, boolean busy) {
        resting -= delta;
        leaving -= delta;
        if (leaving > 0) {
            return OptionalDouble.of(heading);
        }
        OptionalDouble gap = busy || resting > 0 ? OptionalDouble.empty() : escape(bearings);
        if (gap.isPresent()) {
            heading = gap.getAsDouble();
            leaving = BREAKOUT_SECONDS;
            resting = REST_SECONDS;
        }
        return gap;
    }

    void reset() {
        leaving = 0;
        resting = 0;
    }

    static OptionalDouble escape(double[] bearings) {
        if (bearings.length < 2) {
            return OptionalDouble.empty();
        }
        double[] around = bearings.clone();
        Arrays.sort(around);
        double widest = around[0] + 2 * Math.PI - around[around.length - 1];
        double from = around[around.length - 1];
        for (int index = 1; index < around.length; index++) {
            double gap = around[index] - around[index - 1];
            if (gap > widest) {
                widest = gap;
                from = around[index - 1];
            }
        }
        return 2 * Math.PI - widest < SURROUNDED ? OptionalDouble.empty()
            : OptionalDouble.of(Math.IEEEremainder(from + widest / 2, 2 * Math.PI));
    }
}
