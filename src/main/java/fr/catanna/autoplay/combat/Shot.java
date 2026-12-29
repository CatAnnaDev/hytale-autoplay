package fr.catanna.autoplay.combat;

public record Shot(double blow, double seconds, double windup, double speed, double blast) {
    static final double RANGE = 16;
    private static final double LEAST_CYCLE = 1;

    double lands(double distance) {
        return windup + distance / speed;
    }

    double cycle() {
        return Math.max(LEAST_CYCLE, seconds + windup);
    }

    Shot weakened(double share) {
        return new Shot(blow * share, seconds, windup, speed, blast);
    }
}
