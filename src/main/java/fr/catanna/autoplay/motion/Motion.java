package fr.catanna.autoplay.motion;

record Motion(double dx, double dz, double lookX, double lookY, double lookZ, boolean jump, boolean sprint,
              double pace, double ledge, double rise, boolean veer, Footing footing) {
    static final double NO_LEDGE = Double.NEGATIVE_INFINITY;

    Motion(double dx, double dz, double lookX, double lookY, double lookZ, boolean jump, boolean sprint,
           double pace, double ledge) {
        this(dx, dz, lookX, lookY, lookZ, jump, sprint, pace, ledge, Buoyancy.UNGUIDED, false, Footing.LEVEL);
    }

    boolean climbs() {
        return ledge != NO_LEDGE;
    }

    Motion careful(double limit) {
        return new Motion(dx, dz, lookX, lookY, lookZ, jump, false, Math.min(pace, limit), ledge, rise, veer, footing);
    }

    Motion veering() {
        return new Motion(dx, dz, lookX, lookY, lookZ, jump, false, pace, ledge, rise, true, footing);
    }
}
