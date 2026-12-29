package fr.catanna.autoplay.motion;

final class Swivel {
    record Pace(double stiffness, double easing, double limit) {}

    static final Pace CALM = new Pace(9, 14, Math.toRadians(170));
    static final Pace BRISK = new Pace(20, 30, Math.toRadians(480));
    private static final double STILL_ANGLE = Math.toRadians(0.15);
    private static final double STILL_SPEED = Math.toRadians(1);

    private double angle;
    private double speed;
    private double eased;

    void reset(double start) {
        angle = start;
        speed = 0;
        eased = start;
    }

    void turn(double delta, double wanted, Pace pace) {
        eased += Math.IEEEremainder(wanted - eased, 2 * Math.PI) * (1 - Math.exp(-pace.easing * delta));
        double offset = Math.IEEEremainder(angle - eased, 2 * Math.PI);
        double decay = Math.exp(-pace.stiffness * delta);
        double push = (speed + pace.stiffness * offset) * delta;
        double next = (offset + push) * decay;
        double limit = pace.limit * delta;
        double change = Math.clamp(next - offset, -limit, limit);
        speed = Math.clamp((speed - pace.stiffness * push) * decay, -pace.limit, pace.limit);
        angle = Math.IEEEremainder(angle + change, 2 * Math.PI);
    }

    boolean settled(double wanted) {
        return Math.abs(speed) < STILL_SPEED && Gaze.gap(angle, wanted) < STILL_ANGLE;
    }

    double angle() {
        return angle;
    }
}
