package fr.catanna.autoplay.motion;

final class Stride {
    private static final double RESPONSE = 9;
    private static final double MAX_STEP_SECONDS = 0.1;
    private static final double SHARPEST = 0.35;
    private static final double STANDING = 1;

    private double x;
    private double z;

    void adopt(double velocityX, double velocityZ) {
        x = velocityX;
        z = velocityZ;
    }

    void push(double delta, double wantedX, double wantedZ) {
        double speed = Math.hypot(x, z);
        double wanted = Math.hypot(wantedX, wantedZ);
        double ease = 1;
        if (speed > STANDING && wanted > STANDING) {
            ease = Math.clamp((x * wantedX + z * wantedZ) / (speed * wanted), SHARPEST, 1);
        }
        double share = 1 - Math.exp(-RESPONSE * Math.min(delta, MAX_STEP_SECONDS));
        x += (wantedX * ease - x) * share;
        z += (wantedZ * ease - z) * share;
    }

    double x() {
        return x;
    }

    double z() {
        return z;
    }
}
