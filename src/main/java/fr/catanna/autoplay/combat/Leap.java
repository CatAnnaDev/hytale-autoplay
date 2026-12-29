package fr.catanna.autoplay.combat;

final class Leap {
    private static final double CLEAR = 0.3;
    private static final double TOUCHING = 0.15;
    private static final double RISING_SECONDS = 0.5;
    private static final double LANDED = -1;

    private double floor;
    private double height;
    private double fall;
    private boolean aloft;
    private boolean landed;

    Leap(double y) {
        ground(y);
    }

    void ground(double y) {
        floor = y;
        height = 0;
        fall = 0;
        aloft = false;
        landed = false;
    }

    void rise(float delta, double y) {
        double next = y - floor;
        fall = delta > 0 ? (height - next) / delta : 0;
        height = next;
        aloft |= height > CLEAR;
        landed |= aloft && (height < TOUCHING || fall == 0);
    }

    double left() {
        if (landed) {
            return LANDED;
        }
        return aloft && fall > 0 ? Math.min(RISING_SECONDS, height / fall) : RISING_SECONDS;
    }
}
