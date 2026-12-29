package fr.catanna.autoplay.combat;

import java.util.List;

public final class Instinct {
    public enum Stance { CALM, FIGHT, FLEE }

    private static final double CAUTION = 1.3;
    private static final double CLOSING_SPEED = 4.4;
    private static final double SCATTER = 5;
    private static final double CAUGHT_SECONDS = 4;

    private Instinct() {}

    public static boolean winnable(float ownHealth, double damagePerSecond, List<Foe> foes) {
        return winnable(ownHealth, damagePerSecond, foes, 1);
    }

    public static boolean winnable(float ownHealth, double damagePerSecond, List<Foe> foes, double exposure) {
        return bearable(harm(damagePerSecond, foes, Double.POSITIVE_INFINITY) * exposure, ownHealth);
    }

    static double harm(double damagePerSecond, List<Foe> foes, double range) {
        double seconds = 0;
        double harm = 0;
        boolean closed = false;
        for (Foe foe : foes) {
            if (!foe.hunting() && foe.distance() > range) {
                continue;
            }
            if (foe.bite().ranged()) {
                double walk = Math.max(0, foe.distance() - Combat.REACH);
                seconds += (closed ? Math.min(walk, SCATTER) : walk) / CLOSING_SPEED;
                closed = true;
            }
            seconds += foe.health() / damagePerSecond;
            harm += foe.bite().harm(seconds, foe.distance());
        }
        return harm;
    }

    private static boolean bearable(double harm, float ownHealth) {
        return harm * CAUTION < ownHealth;
    }
}
