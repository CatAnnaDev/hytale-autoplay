package fr.catanna.autoplay.items;

public record Scene(double gap, double pressure, boolean shot, boolean fleeing, boolean formidable) {
    public static final Scene CALM = new Scene(Double.POSITIVE_INFINITY, 0, false, false, false);

    private static final double CONTACT = 2.75;
    private static final double RUSH_SPEED = 7;
    private static final double CATCH_UP_SPEED = 2.5;

    boolean calm() {
        return this == CALM;
    }

    double harm(double seconds) {
        if (pressure <= 0) {
            return 0;
        }
        double respite = shot ? 0 : Math.max(0, gap - CONTACT) / (fleeing ? CATCH_UP_SPEED : RUSH_SPEED);
        return pressure * Math.max(0, seconds - respite);
    }
}
