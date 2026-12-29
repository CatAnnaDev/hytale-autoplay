package fr.catanna.autoplay.combat;

import java.util.List;

public record Bite(double blow, double seconds, double windup, double reach, Shot shot, List<Swing> swings,
                   double softened, double leap) {
    static final double USUAL_REACH = 2.5;
    static final double MARGIN = 0.4;
    private static final double SHOOTING_REACH = 5;
    private static final double HARMLESS = 1;
    private static final double NEVER = 60;

    public Bite(double blow, double seconds) {
        this(blow, seconds, 0, USUAL_REACH);
    }

    public Bite(double blow, double seconds, double windup, double reach) {
        this(blow, seconds, windup, reach, null, List.of(), 1, Swing.GROUNDED);
    }

    static Bite of(Shot shot) {
        return new Bite(shot.blow(), shot.seconds(), shot.windup(), Shot.RANGE, shot, List.of(), 1, Swing.GROUNDED);
    }

    Bite with(Shot thrown) {
        return new Bite(blow, seconds, windup, reach, thrown, swings, softened, leap);
    }

    Bite paced(double rhythm) {
        return new Bite(blow, rhythm, windup, reach, shot, swings, softened, leap);
    }

    boolean hasty() {
        return swings.stream().mapToDouble(Swing::windup).filter(time -> time > 0).min().orElse(windup)
            < Reflex.REACTION_SECONDS;
    }

    Bite idle() {
        return new Bite(blow, seconds, NEVER, reach);
    }

    Bite swung(int index) {
        return index < 0 || index >= swings.size() ? this
            : new Bite(blow, seconds, swings.get(index).windup(),
                swings.get(index).reach(), shot, swings, softened,
                swings.get(index).leap());
    }

    Bite through(double physical, double projectile) {
        double share = ranged() && shot != null ? projectile : physical;
        return new Bite(blow * share, seconds, windup, reach, shot == null ? null : shot.weakened(projectile), swings,
            share, leap);
    }

    public boolean ranged() {
        return reach > SHOOTING_REACH;
    }

    boolean touches(double distance) {
        return distance <= reach + Sweep.BODY + MARGIN;
    }

    boolean flies(double distance) {
        return shot != null && (ranged() || !touches(distance));
    }

    double strikes(double distance) {
        return flies(distance) ? shot.lands(distance) : windup;
    }

    double danger(double distance) {
        return flies(distance) ? shot.blow() : blow;
    }

    double force(double distance) {
        return softened > 0 ? danger(distance) / softened : 0;
    }

    boolean harmless() {
        return blow <= HARMLESS;
    }

    public double perSecond() {
        return blow / seconds;
    }

    double perSecond(double distance) {
        return flies(distance) ? shot.blow() / shot.cycle() : perSecond();
    }

    double harm(double duration, double distance) {
        return danger(distance) * (Math.floor(duration / (flies(distance) ? shot.cycle() : seconds)) + 1);
    }

    public String tell(double distance) {
        return flies(distance) ? "shoots %.0f every %.1f s".formatted(shot.blow(), shot.cycle())
            : "hits %.0f every %.1f s".formatted(blow, seconds);
    }
}
